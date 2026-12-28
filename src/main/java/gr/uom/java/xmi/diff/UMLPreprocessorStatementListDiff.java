package gr.uom.java.xmi.diff;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;

import org.apache.commons.lang3.tuple.Pair;

import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLPreprocessorStatement;

public class UMLPreprocessorStatementListDiff {
	private List<UMLPreprocessorStatement> removedStatements;
	private List<UMLPreprocessorStatement> addedStatements;
	private List<Pair<UMLPreprocessorStatement, UMLPreprocessorStatement>> commonStatements;
	private List<Pair<UMLPreprocessorStatement, UMLPreprocessorStatement>> changedStatements;

	//the functions the class diff paired, in both directions, so that the directives in their bodies are paired only with each other
	private final Map<UMLOperation, UMLOperation> pairedOperations;

	public UMLPreprocessorStatementListDiff(List<UMLPreprocessorStatement> oldStatements, List<UMLPreprocessorStatement> newStatements) {
		this(oldStatements, newStatements, new IdentityHashMap<>());
	}

	public UMLPreprocessorStatementListDiff(List<UMLPreprocessorStatement> oldStatements, List<UMLPreprocessorStatement> newStatements, Map<UMLOperation, UMLOperation> pairedOperations) {
		this.pairedOperations = pairedOperations;
		this.changedStatements = new ArrayList<>();
		this.commonStatements = new ArrayList<>();
		Map<UMLPreprocessorStatement, UMLPreprocessorStatement> pairedOldToNew = new IdentityHashMap<>();
		Map<UMLPreprocessorStatement, UMLPreprocessorStatement> pairedNewToOld = new IdentityHashMap<>();
		List<UMLPreprocessorStatement> oldStatementsCopy = new ArrayList<>(oldStatements);
		List<UMLPreprocessorStatement> newStatementsCopy = new ArrayList<>(newStatements);
		if(oldStatements.size() <= newStatements.size()) {
			Iterator<UMLPreprocessorStatement> it = oldStatementsCopy.iterator();
			while(it.hasNext()) {
				UMLPreprocessorStatement statement = it.next();
				int oldIndexOf = identityIndexOf(statement, oldStatementsCopy);
				int newIndexOf = indexOfCorrespondingStatement(statement, newStatementsCopy, pairedOldToNew, oldStatementsCopy);
				if(oldIndexOf != -1 && newIndexOf != -1) {
					UMLPreprocessorStatement oldStatement = oldStatementsCopy.get(oldIndexOf);
					UMLPreprocessorStatement newStatement = newStatementsCopy.get(newIndexOf);
					Pair<UMLPreprocessorStatement, UMLPreprocessorStatement> pair = Pair.of(oldStatement, newStatement);
					if(oldStatement.getValue().isPresent() && newStatement.getValue().isPresent()) {
						if(oldStatement.getValue().get().equals(newStatement.getValue().get())) {
							UMLPreprocessorStatement anotherNewStatement = anotherEqualStatementExistsWithSameNamespace(oldStatement, newStatement, newStatementsCopy);
							if(anotherNewStatement != null) {
								pair = Pair.of(oldStatement, anotherNewStatement);
							}
							commonStatements.add(pair);
						}
						else {
							changedStatements.add(pair);
						}
					}
					else {
						UMLPreprocessorStatement anotherNewStatement = anotherEqualStatementExistsWithSameNamespace(oldStatement, newStatement, newStatementsCopy);
						if(anotherNewStatement != null) {
							pair = Pair.of(oldStatement, anotherNewStatement);
						}
						commonStatements.add(pair);
					}
					it.remove();
					pairedOldToNew.put(oldStatement, newStatementsCopy.get(newIndexOf));
					newStatementsCopy.remove(newIndexOf);
				}
			}
		}
		else if(newStatements.size() < oldStatements.size()) {
			Iterator<UMLPreprocessorStatement> it = newStatementsCopy.iterator();
			while(it.hasNext()) {
				UMLPreprocessorStatement statement = it.next();
				int oldIndexOf = indexOfCorrespondingStatement(statement, oldStatementsCopy, pairedNewToOld, newStatementsCopy);
				int newIndexOf = identityIndexOf(statement, newStatementsCopy);
				if(oldIndexOf != -1 && newIndexOf != -1) {
					UMLPreprocessorStatement oldStatement = oldStatementsCopy.get(oldIndexOf);
					UMLPreprocessorStatement newStatement = newStatementsCopy.get(newIndexOf);
					Pair<UMLPreprocessorStatement, UMLPreprocessorStatement> pair = Pair.of(oldStatement, newStatement);
					if(oldStatement.getValue().isPresent() && newStatement.getValue().isPresent()) {
						if(oldStatement.getValue().get().equals(newStatement.getValue().get())) {
							commonStatements.add(pair);
						}
						else {
							changedStatements.add(pair);
						}
					}
					else {
						commonStatements.add(pair);
					}
					it.remove();
					pairedNewToOld.put(newStatement, oldStatementsCopy.get(oldIndexOf));
					oldStatementsCopy.remove(oldIndexOf);
				}
			}
		}
		List<UMLPreprocessorStatement> oldToBeRemoved = new ArrayList<UMLPreprocessorStatement>();
		List<UMLPreprocessorStatement> newToBeRemoved = new ArrayList<UMLPreprocessorStatement>();
		//the remaining statements of the same type and name have a changed value, i.e., #define FEATURE_DIAGNOSTICS 1 -> #define FEATURE_DIAGNOSTICS 0
		for(UMLPreprocessorStatement oldStatement : oldStatementsCopy) {
			if(oldStatement.getName().isPresent()) {
				for(UMLPreprocessorStatement newStatement : newStatementsCopy) {
					if(newStatement.getType() == oldStatement.getType() && newStatement.getName().equals(oldStatement.getName()) && newToBeRemoved.stream().noneMatch(statement -> statement == newStatement)) {
						changedStatements.add(Pair.of(oldStatement, newStatement));
						oldToBeRemoved.add(oldStatement);
						newToBeRemoved.add(newStatement);
						break;
					}
				}
			}
		}
		removeByIdentity(oldStatementsCopy, oldToBeRemoved);
		removeByIdentity(newStatementsCopy, newToBeRemoved);
		oldToBeRemoved.clear();
		newToBeRemoved.clear();
		pairConditionalsWithChangedCondition(oldStatementsCopy, newStatementsCopy, oldStatements, newStatements);
		//check if some of the remaining statements of the same type have equal values, i.e., #define A 0 -> #define B 0, but not #if 0 -> #define B 0
		//each one is paired once, and the ones controlling the same code are paired first, i.e., the #[cfg(feature = "mcp")] of the match arms moved to an extracted function
		pairStatements(oldStatementsCopy, newStatementsCopy, UMLPreprocessorStatementListDiff::haveEqualValuesAndBlocks);
		pairStatements(oldStatementsCopy, newStatementsCopy, UMLPreprocessorStatementListDiff::haveEqualValues);
		pairStatementsInPairedBranches(oldStatementsCopy, newStatementsCopy, oldStatements, newStatements);
		//handles modified include statements, because the parent container is moved
		for(UMLPreprocessorStatement oldStatement : oldStatementsCopy) {
			if(oldStatement.getName().isPresent()) {
				String rawName1 = oldStatement.getName().get();
				if(rawName1.startsWith("../"))
					rawName1 = rawName1.replace("../", "");
				for(UMLPreprocessorStatement newStatement : newStatementsCopy) {
					if(newStatement.getName().isPresent() && !alreadyMatchedInChangedStatements(newStatement)) {
						String rawName2 = newStatement.getName().get();
						if(rawName2.startsWith("../"))
							rawName2 = rawName2.replace("../", "");
						if(rawName1.equals(rawName2) || rawName2.endsWith(rawName1) || rawName1.endsWith(rawName2)) {
							Pair<UMLPreprocessorStatement, UMLPreprocessorStatement> pair = Pair.of(oldStatement, newStatement);
							changedStatements.add(pair);
							oldToBeRemoved.add(oldStatement);
							newToBeRemoved.add(newStatement);
							break;
						}
					}
				}
			}
		}
		removeByIdentity(oldStatementsCopy, oldToBeRemoved);
		removeByIdentity(newStatementsCopy, newToBeRemoved);
		this.removedStatements = oldStatementsCopy;
		this.addedStatements = newStatementsCopy;
	}

	private static final double CONDITIONAL_BLOCK_SIMILARITY = 0.5;

	//the remaining opening conditional directives of the same type and scope, whose blocks are similar, have a changed condition,
	//and their #elif, #else and #endif correspond, i.e., #ifndef CONFIG_ARCH_THREAD_INFO_ALLOCATOR ... #endif -> #ifndef CONFIG_ARCH_THREAD_STACK_ALLOCATOR ... #endif;
	//the blocks are similar when either the whole groups or the branches the opening directives control, up to their first #elif or #else, are,
	//so that the code removed from an #else branch does not hide the changed condition, i.e., #ifdef USE_OPENSSL -> #ifdef USE_OPENSSL_SHA256
	//with the generic implementation of the #else removed (curl ff18b2469c), and the reordered branches do not hide it either,
	//i.e., #ifdef HAVE_BORINGSSL_LIKE typedef uint32_t ... -> #ifdef LIBRESSL_VERSION_NUMBER typedef long ... (curl 6163566461)
	private void pairConditionalsWithChangedCondition(List<UMLPreprocessorStatement> oldStatements, List<UMLPreprocessorStatement> newStatements,
			List<UMLPreprocessorStatement> allOldStatements, List<UMLPreprocessorStatement> allNewStatements) {
		Map<UMLPreprocessorStatement, UMLPreprocessorStatement> pairedOpenings = new IdentityHashMap<>();
		for(UMLPreprocessorStatement oldStatement : oldStatements) {
			if(!oldStatement.isOpeningConditional() || oldStatement.getBlockText().isEmpty()) {
				continue;
			}
			String oldBranch = openingBranchText(oldStatement, allOldStatements);
			UMLPreprocessorStatement best = null;
			double bestSimilarity = CONDITIONAL_BLOCK_SIMILARITY;
			for(UMLPreprocessorStatement newStatement : newStatements) {
				if(newStatement.getType() == oldStatement.getType() && newStatement.getBlockText().isPresent() && !pairedOpenings.containsValue(newStatement) &&
						sameScope(newStatement, oldStatement)) {
					double similarity = Math.max(tokenSimilarity(oldStatement.getBlockText().get(), newStatement.getBlockText().get()),
							tokenSimilarity(oldBranch, openingBranchText(newStatement, allNewStatements)));
					if(similarity >= bestSimilarity) {
						bestSimilarity = similarity;
						best = newStatement;
					}
				}
			}
			if(best != null) {
				pairedOpenings.put(oldStatement, best);
			}
		}
		if(pairedOpenings.isEmpty()) {
			return;
		}
		List<UMLPreprocessorStatement> oldToBeRemoved = new ArrayList<>();
		List<UMLPreprocessorStatement> newToBeRemoved = new ArrayList<>();
		for(Map.Entry<UMLPreprocessorStatement, UMLPreprocessorStatement> entry : pairedOpenings.entrySet()) {
			changedStatements.add(Pair.of(entry.getKey(), entry.getValue()));
			oldToBeRemoved.add(entry.getKey());
			newToBeRemoved.add(entry.getValue());
		}
		//the #elif, #else and #endif following the paired opening directives, in order of type
		for(UMLPreprocessorStatement oldStatement : oldStatements) {
			if(oldStatement.getPrevious().isEmpty() || !pairedOpenings.containsKey(oldStatement.getPrevious().get())) {
				continue;
			}
			UMLPreprocessorStatement counterpart = pairedOpenings.get(oldStatement.getPrevious().get());
			for(UMLPreprocessorStatement newStatement : newStatements) {
				if(newStatement.getType() == oldStatement.getType() && newStatement.getPrevious().isPresent() && newStatement.getPrevious().get() == counterpart &&
						newToBeRemoved.stream().noneMatch(statement -> statement == newStatement)) {
					Pair<UMLPreprocessorStatement, UMLPreprocessorStatement> pair = Pair.of(oldStatement, newStatement);
					if(oldStatement.getValue().equals(newStatement.getValue())) {
						commonStatements.add(pair);
					}
					else {
						changedStatements.add(pair);
					}
					oldToBeRemoved.add(oldStatement);
					newToBeRemoved.add(newStatement);
					break;
				}
			}
		}
		removeByIdentity(oldStatements, oldToBeRemoved);
		removeByIdentity(newStatements, newToBeRemoved);
	}

	//the remaining nameless statements of the same type, each the only one of its type in the paired branches enclosing them,
	//i.e., #error "disabled v1 fixture error" -> #error "disabled v2 fixture error" in #if 0
	private void pairStatementsInPairedBranches(List<UMLPreprocessorStatement> oldStatementsCopy, List<UMLPreprocessorStatement> newStatementsCopy,
			List<UMLPreprocessorStatement> oldStatements, List<UMLPreprocessorStatement> newStatements) {
		Map<UMLPreprocessorStatement, UMLPreprocessorStatement> pairedBranches = new IdentityHashMap<>();
		for(Pair<UMLPreprocessorStatement, UMLPreprocessorStatement> pair : commonStatements) {
			pairedBranches.put(pair.getLeft(), pair.getRight());
		}
		for(Pair<UMLPreprocessorStatement, UMLPreprocessorStatement> pair : changedStatements) {
			pairedBranches.put(pair.getLeft(), pair.getRight());
		}
		List<UMLPreprocessorStatement> oldToBeRemoved = new ArrayList<>();
		List<UMLPreprocessorStatement> newToBeRemoved = new ArrayList<>();
		for(UMLPreprocessorStatement oldStatement : oldStatementsCopy) {
			if(oldStatement.getName().isPresent() || oldStatement.getValue().isEmpty() || oldStatement.isConditional()) {
				continue;
			}
			UMLPreprocessorStatement oldBranch = enclosingBranch(oldStatement, oldStatements);
			UMLPreprocessorStatement newBranch = oldBranch != null ? pairedBranches.get(oldBranch) : null;
			if(newBranch == null) {
				continue;
			}
			List<UMLPreprocessorStatement> oldCandidates = statementsOfTypeInBranch(oldStatement, oldBranch, oldStatementsCopy, oldStatements);
			List<UMLPreprocessorStatement> newCandidates = statementsOfTypeInBranch(oldStatement, newBranch, newStatementsCopy, newStatements);
			if(oldCandidates.size() == 1 && newCandidates.size() == 1) {
				UMLPreprocessorStatement newStatement = newCandidates.get(0);
				Pair<UMLPreprocessorStatement, UMLPreprocessorStatement> pair = Pair.of(oldStatement, newStatement);
				if(oldStatement.getValue().equals(newStatement.getValue())) {
					commonStatements.add(pair);
				}
				else {
					changedStatements.add(pair);
				}
				oldToBeRemoved.add(oldStatement);
				newToBeRemoved.add(newStatement);
			}
		}
		removeByIdentity(oldStatementsCopy, oldToBeRemoved);
		removeByIdentity(newStatementsCopy, newToBeRemoved);
	}

	//the nameless statements with a value of the type of the statement in the branch
	private static List<UMLPreprocessorStatement> statementsOfTypeInBranch(UMLPreprocessorStatement statement, UMLPreprocessorStatement branch,
			List<UMLPreprocessorStatement> candidates, List<UMLPreprocessorStatement> statements) {
		List<UMLPreprocessorStatement> inBranch = new ArrayList<>();
		for(UMLPreprocessorStatement candidate : candidates) {
			if(candidate.getType() == statement.getType() && candidate.getName().isEmpty() && candidate.getValue().isPresent() && enclosingBranch(candidate, statements) == branch) {
				inBranch.add(candidate);
			}
		}
		return inBranch;
	}

	//the innermost #if, #ifdef, #ifndef, #elif or #else branch containing the statement
	private static UMLPreprocessorStatement enclosingBranch(UMLPreprocessorStatement statement, List<UMLPreprocessorStatement> statements) {
		UMLPreprocessorStatement innermost = null;
		for(UMLPreprocessorStatement branch : statements) {
			if(branch != statement && branch.isConditional() && branch.getLocationInfo().subsumes(statement.getLocationInfo()) &&
					(innermost == null || branch.getLocationInfo().getLength() < innermost.getLocationInfo().getLength())) {
				innermost = branch;
			}
		}
		return innermost;
	}

	//each old statement is paired with the first new statement satisfying the condition, and both are removed from the remaining ones
	private void pairStatements(List<UMLPreprocessorStatement> oldStatements, List<UMLPreprocessorStatement> newStatements,
			BiPredicate<UMLPreprocessorStatement, UMLPreprocessorStatement> condition) {
		Iterator<UMLPreprocessorStatement> oldIterator = oldStatements.iterator();
		while(oldIterator.hasNext()) {
			UMLPreprocessorStatement oldStatement = oldIterator.next();
			Iterator<UMLPreprocessorStatement> newIterator = newStatements.iterator();
			while(newIterator.hasNext()) {
				UMLPreprocessorStatement newStatement = newIterator.next();
				if(condition.test(oldStatement, newStatement)) {
					changedStatements.add(Pair.of(oldStatement, newStatement));
					oldIterator.remove();
					newIterator.remove();
					break;
				}
			}
		}
	}

	private static boolean haveEqualValues(UMLPreprocessorStatement oldStatement, UMLPreprocessorStatement newStatement) {
		return oldStatement.getType() == newStatement.getType() && oldStatement.getValue().isPresent() && oldStatement.getValue().equals(newStatement.getValue());
	}

	private static boolean haveEqualValuesAndBlocks(UMLPreprocessorStatement oldStatement, UMLPreprocessorStatement newStatement) {
		return haveEqualValues(oldStatement, newStatement) && oldStatement.getBlockText().isPresent() && oldStatement.getBlockText().equals(newStatement.getBlockText());
	}

	//the statements themselves, as the directives with the same condition are equal
	private static void removeByIdentity(List<UMLPreprocessorStatement> statements, List<UMLPreprocessorStatement> toBeRemoved) {
		statements.removeIf(statement -> toBeRemoved.stream().anyMatch(removed -> removed == statement));
	}

	//the index of the statement itself, as the directives with the same condition are equal
	private static int identityIndexOf(UMLPreprocessorStatement statement, List<UMLPreprocessorStatement> statements) {
		for(int i=0; i<statements.size(); i++) {
			if(statements.get(i) == statement) {
				return i;
			}
		}
		return -1;
	}

	//the equal statement corresponding to the given one, i.e., among several #if LANG_CXX11, the one controlling the same declarations,
	//and for an #else, #elif or #endif, the one following the counterpart of its #if
	private int indexOfCorrespondingStatement(UMLPreprocessorStatement statement, List<UMLPreprocessorStatement> candidates,
			Map<UMLPreprocessorStatement, UMLPreprocessorStatement> paired, List<UMLPreprocessorStatement> siblings) {
		List<Integer> equalIndices = new ArrayList<>();
		for(int i=0; i<candidates.size(); i++) {
			if(candidates.get(i).equals(statement)) {
				equalIndices.add(i);
			}
		}
		//an #else, #elif or #endif corresponds only to the one of the counterpart of its #if
		if(statement.getPrevious().isPresent()) {
			UMLPreprocessorStatement counterpart = paired.get(statement.getPrevious().get());
			for(int index : equalIndices) {
				if(counterpart != null && candidates.get(index).getPrevious().isPresent() && candidates.get(index).getPrevious().get() == counterpart) {
					return index;
				}
			}
			return -1;
		}
		if(equalIndices.isEmpty()) {
			return -1;
		}
		//the equal directives in the same function body, or at file scope, i.e., #ifdef X around declarations is not paired with #ifdef X in a function body,
		//also when there is only one, i.e., the added #ifdef LIBRESSL_VERSION_NUMBER around typedef long ctx_option_t; of curl lib/vtls/openssl.c
		//is not paired with the one in the body of Curl_ossl_version(), which the one in the new body gets
		List<Integer> sameScopeIndices = new ArrayList<>();
		for(int index : equalIndices) {
			if(sameScope(candidates.get(index), statement)) {
				sameScopeIndices.add(index);
			}
		}
		if(sameScopeIndices.size() == 1) {
			return moreSimilarSibling(statement, candidates.get(sameScopeIndices.get(0)), siblings) ? -1 : sameScopeIndices.get(0);
		}
		else if(sameScopeIndices.size() > 1) {
			equalIndices = sameScopeIndices;
		}
		//none of the equal directives is in the same scope, i.e., the added #ifdef DYNAMIC_CRC_TABLE around the functions of zlib crc32.c,
		//after the one around the tables was paired, is not paired with the #ifdef DYNAMIC_CRC_TABLE in the body of get_crc_table()
		else {
			return -1;
		}
		if(statement.getBlockText().isPresent()) {
			String blockText = statement.getBlockText().get();
			int best = equalIndices.get(0);
			double bestSimilarity = -1;
			for(int index : equalIndices) {
				Optional<String> candidateText = candidates.get(index).getBlockText();
				if(candidateText.isPresent()) {
					if(candidateText.get().equals(blockText)) {
						return index;
					}
					double similarity = tokenSimilarity(blockText, candidateText.get());
					if(similarity > bestSimilarity) {
						bestSimilarity = similarity;
						best = index;
					}
				}
			}
			return moreSimilarSibling(statement, candidates.get(best), siblings) ? -1 : best;
		}
		return equalIndices.get(0);
	}

	//another equal directive of the same side in the same scope, not paired yet, has a block more similar to the candidate, so that it gets the candidate,
	//i.e., #ifdef DYNAMIC_CRC_TABLE around the functions making the tables of zlib crc32.c gets the one of the parent version, which also had the tables,
	//and the added #ifdef DYNAMIC_CRC_TABLE around the table of powers before it does not
	private boolean moreSimilarSibling(UMLPreprocessorStatement statement, UMLPreprocessorStatement candidate, List<UMLPreprocessorStatement> siblings) {
		if(statement.getBlockText().isEmpty() || candidate.getBlockText().isEmpty()) {
			return false;
		}
		double similarity = tokenSimilarity(statement.getBlockText().get(), candidate.getBlockText().get());
		for(UMLPreprocessorStatement sibling : siblings) {
			if(sibling != statement && sibling.equals(statement) && sameScope(sibling, candidate) && sibling.getBlockText().isPresent() &&
					tokenSimilarity(sibling.getBlockText().get(), candidate.getBlockText().get()) > similarity) {
				return true;
			}
		}
		return false;
	}

	//two directives of different versions are in the same scope: in the bodies of two functions the class diff paired, or else in functions with the same name or both at file scope,
	//i.e., the #if in Remove(TKey key) is not paired with the one in its overload Remove(object key) (Newtonsoft.Json 44bc7ea2 DictionaryWrapper.cs)
	private boolean sameScope(UMLPreprocessorStatement statement1, UMLPreprocessorStatement statement2) {
		UMLOperation operation1 = statement1.getEnclosingOperation();
		UMLOperation operation2 = statement2.getEnclosingOperation();
		UMLOperation pair1 = operation1 != null ? pairedOperations.get(operation1) : null;
		UMLOperation pair2 = operation2 != null ? pairedOperations.get(operation2) : null;
		if(pair1 != null || pair2 != null) {
			return pair1 == operation2;
		}
		return statement1.getEnclosingFunction().equals(statement2.getEnclosingFunction());
	}

	//the text of the branch controlled by an opening conditional directive, from the directive to its first #elif, #else or #endif
	private static String openingBranchText(UMLPreprocessorStatement opening, List<UMLPreprocessorStatement> statements) {
		String blockText = opening.getBlockText().get();
		int start = opening.getLocationInfo().getStartOffset();
		int end = start + blockText.length();
		for(UMLPreprocessorStatement statement : statements) {
			if(statement.getPrevious().isPresent() && statement.getPrevious().get() == opening) {
				end = Math.min(end, statement.getLocationInfo().getStartOffset());
			}
		}
		return blockText.substring(0, Math.max(0, end - start));
	}

	//the Jaccard similarity of the identifier and literal tokens of two code blocks
	private static double tokenSimilarity(String text1, String text2) {
		Set<String> tokens1 = new HashSet<>(Arrays.asList(text1.split("\\W+")));
		Set<String> tokens2 = new HashSet<>(Arrays.asList(text2.split("\\W+")));
		Set<String> union = new HashSet<>(tokens1);
		union.addAll(tokens2);
		tokens1.retainAll(tokens2);
		return union.isEmpty() ? 0 : (double)tokens1.size()/union.size();
	}

	private UMLPreprocessorStatement anotherEqualStatementExistsWithSameNamespace(UMLPreprocessorStatement oldStatement, UMLPreprocessorStatement newStatement, List<UMLPreprocessorStatement> newStatements) {
		if(!newStatement.getParentNamespaces().equals(oldStatement.getParentNamespaces())) {
			for(UMLPreprocessorStatement statement : newStatements) {
				if(newStatement != statement && statement.equals(oldStatement) && statement.getParentNamespaces().equals(oldStatement.getParentNamespaces())) {
					return statement;
				}
			}
		}
		return null;
	}

	private boolean alreadyMatchedInChangedStatements(UMLPreprocessorStatement newStatement) {
		for(Pair<UMLPreprocessorStatement, UMLPreprocessorStatement> pair : changedStatements) {
			if(pair.getRight() == newStatement) {
				return true;
			}
		}
		return false;
	}

	private UMLPreprocessorStatement findMatchingStatement(List<UMLPreprocessorStatement> statements, String name) {
		for(UMLPreprocessorStatement statement : statements) {
			if(statement.getName().isPresent()) {
				String rawName = statement.getName().get();
				if(rawName.startsWith("../"))
					rawName = rawName.replace("../", "");
				if(name.endsWith(rawName))
					return statement;
			}
		}
		return null;
	}

	public void findPreprocessorStatementChanges(String nameBefore, String nameAfter) {
		UMLPreprocessorStatement removedStatement = findMatchingStatement(removedStatements, nameBefore);
		UMLPreprocessorStatement addedStatement = findMatchingStatement(addedStatements, nameAfter);
		if(removedStatement != null && addedStatement != null) {
			Pair<UMLPreprocessorStatement, UMLPreprocessorStatement> pair = Pair.of(removedStatement, addedStatement);
			changedStatements.add(pair);
			removedStatements.removeIf(statement -> statement == removedStatement);
			addedStatements.removeIf(statement -> statement == addedStatement);
		}
	}

	//the removed definitions with the name before paired in order with the added definitions with the name after, i.e., the variants of a macro in sibling branches
	public void pairRenamedDefinitions(String nameBefore, String nameAfter) {
		List<UMLPreprocessorStatement> removed = new ArrayList<>();
		List<UMLPreprocessorStatement> added = new ArrayList<>();
		for(UMLPreprocessorStatement statement : removedStatements) {
			if(statement.isDefinition() && statement.getName().equals(Optional.of(nameBefore))) {
				removed.add(statement);
			}
		}
		for(UMLPreprocessorStatement statement : addedStatements) {
			if(statement.isDefinition() && statement.getName().equals(Optional.of(nameAfter))) {
				added.add(statement);
			}
		}
		for(int i=0; i<Math.min(removed.size(), added.size()); i++) {
			UMLPreprocessorStatement removedStatement = removed.get(i);
			UMLPreprocessorStatement addedStatement = added.get(i);
			changedStatements.add(Pair.of(removedStatement, addedStatement));
			removedStatements.removeIf(statement -> statement == removedStatement);
			addedStatements.removeIf(statement -> statement == addedStatement);
		}
	}

	public List<UMLPreprocessorStatement> getRemovedStatements() {
		return removedStatements;
	}

	public List<UMLPreprocessorStatement> getAddedStatements() {
		return addedStatements;
	}

	public List<Pair<UMLPreprocessorStatement, UMLPreprocessorStatement>> getCommonStatements() {
		return commonStatements;
	}

	public List<Pair<UMLPreprocessorStatement, UMLPreprocessorStatement>> getChangedStatements() {
		return changedStatements;
	}
}
