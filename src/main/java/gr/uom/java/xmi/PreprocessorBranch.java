package gr.uom.java.xmi;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Function;

//the enclosing preprocessor branches of the C/C++ and C# variants of an operation, type or field, from the outermost one, i.e., #ifdef X[1] > #if Y[0],
//or the conditions of the Rust ones, i.e., #[cfg(unix)] > #[cfg(loom)]
public final class PreprocessorBranch {
	private static final String SEPARATOR = " > ";
	//the start of a Rust condition, which is an attribute of the variant itself and not a branch of a conditional group
	static final String ATTRIBUTE_START = "#[";

	private PreprocessorBranch() {
	}

	public static boolean isAttribute(String branch) {
		return branch.startsWith(ATTRIBUTE_START);
	}

	//the number of enclosing branches the variants have in common, from the outermost one
	public static int commonBranches(String branch1, String branch2) {
		String[] branches1 = branch1 == null ? new String[0] : branch1.split(SEPARATOR);
		String[] branches2 = branch2 == null ? new String[0] : branch2.split(SEPARATOR);
		int common = 0;
		while(common < branches1.length && common < branches2.length && branches1[common].equals(branches2[common])) {
			common++;
		}
		return common;
	}

	//the candidates in the branches closest to the branch of the element, in their order, i.e., size of #ifdef X[1] for size of #ifdef X[1],
	//not size of #ifdef X[0]; all the candidates when none of them is a variant
	public static <T> List<T> closestVariants(List<T> candidates, String branch, Function<T, String> branchOf) {
		if(candidates.size() < 2 || candidates.stream().allMatch(candidate -> branchOf.apply(candidate) == null)) {
			return candidates;
		}
		int max = -1;
		List<T> closest = new ArrayList<>();
		for(T candidate : candidates) {
			int common = commonBranches(branch, branchOf.apply(candidate));
			if(common > max) {
				max = common;
				closest.clear();
			}
			if(common == max) {
				closest.add(candidate);
			}
		}
		return closest;
	}

	//the variants of a member in sibling preprocessor branches have the same identity, so an element is paired only with the element of the other version
	//in the closest branches, and the elements in branches equally close are paired in their order,
	//i.e., free_thread_stack() of #if A[0] with the one of #if A[0] > #ifdef B[0], not with the ones of #ifdef B[1] or #if A[1]
	public static <T> boolean closerVariantExists(T element1, T element2, List<? extends T> elements1, List<? extends T> elements2,
			Function<T, String> branchOf, BiPredicate<T, T> sameIdentity) {
		return closerVariantExists(element1, element2, elements1, elements2, branchOf, sameIdentity, (e1, e2) -> false);
	}

	//the elements in branches equally close are paired first with the one of the same code, i.e., the function without a condition with the variant of #[cfg(not(windows))]
	//that has its body, and not with the one of #[cfg(windows)] declared before it
	public static <T> boolean closerVariantExists(T element1, T element2, List<? extends T> elements1, List<? extends T> elements2,
			Function<T, String> branchOf, BiPredicate<T, T> sameIdentity, BiPredicate<T, T> sameCode) {
		if(branchOf.apply(element1) == null && branchOf.apply(element2) == null) {
			return false;
		}
		if(!sameIdentity.test(element1, element2)) {
			return false;
		}
		int closeness = closeness(element1, element2, branchOf, sameCode);
		int index2 = indexOf(elements2, element2);
		for(int i = 0; i < elements2.size(); i++) {
			T other = elements2.get(i);
			if(other != element2 && sameIdentity.test(element1, other)) {
				int otherCloseness = closeness(element1, other, branchOf, sameCode);
				if(i < index2 ? otherCloseness >= closeness : otherCloseness > closeness) {
					return true;
				}
			}
		}
		int index1 = indexOf(elements1, element1);
		for(int i = 0; i < elements1.size(); i++) {
			T other = elements1.get(i);
			if(other != element1 && sameIdentity.test(other, element2)) {
				int otherCloseness = closeness(other, element2, branchOf, sameCode);
				if(i < index1 ? otherCloseness >= closeness : otherCloseness > closeness) {
					return true;
				}
			}
		}
		return false;
	}

	private static <T> int closeness(T element1, T element2, Function<T, String> branchOf, BiPredicate<T, T> sameCode) {
		return 2 * commonBranches(branchOf.apply(element1), branchOf.apply(element2)) + (sameCode.test(element1, element2) ? 1 : 0);
	}

	private static int indexOf(List<?> elements, Object element) {
		for(int i = 0; i < elements.size(); i++) {
			if(elements.get(i) == element) {
				return i;
			}
		}
		return elements.size();
	}
}
