package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.replacement.Replacement;
import org.refactoringminer.util.PrefixSuffixUtils;

//the texts of two statements before each of their anonymous class declarations, i.e., the code paths to the declarations, by which the declarations of the two statements are matched,
//computed once for each declaration and kept as their ends in the statements, since the declarations are compared pairwise, and a statement nesting thousands of object literals
//has thousands of long texts before them, i.e., the 5,056 and 5,156 object literals of var fbTestFixture = {...} (babel 043d0072 test/tests-flow.js)
class TextsBeforeAnonymousClasses {
	private static final int UNKNOWN = -2;
	private final AbstractCodeFragment statement1;
	private final AbstractCodeFragment statement2;
	private final List<AnonymousClassDeclarationObject> anonymousClassDeclarations1;
	private final List<AnonymousClassDeclarationObject> anonymousClassDeclarations2;
	private final VariableDeclarationContainer container1;
	private final VariableDeclarationContainer container2;
	private final String statementString1;
	private final String statementString2;
	//the end of the text before each declaration in its statement, computed when first needed, or -1 when the text is not a prefix of the statement, i.e., the text of a lambda leaf holding the declaration
	private final int[] ends1;
	private final int[] ends2;
	private final String[] texts1;
	private final String[] texts2;
	private int commonPrefixLength = -1;
	private final Map<String, Integer> firstIndices1 = new HashMap<>();
	//the code replaced by each replacement, found by reference, since the code of an object literal is as long as the statement
	private final List<Replacement> knownReplacements = new ArrayList<>();
	private final List<String> replacedCode = new ArrayList<>();

	TextsBeforeAnonymousClasses(AbstractCodeFragment statement1, AbstractCodeFragment statement2,
			List<AnonymousClassDeclarationObject> anonymousClassDeclarations1, List<AnonymousClassDeclarationObject> anonymousClassDeclarations2,
			VariableDeclarationContainer container1, VariableDeclarationContainer container2) {
		this.statement1 = statement1;
		this.statement2 = statement2;
		this.anonymousClassDeclarations1 = anonymousClassDeclarations1;
		this.anonymousClassDeclarations2 = anonymousClassDeclarations2;
		this.container1 = container1;
		this.container2 = container2;
		this.statementString1 = statement1.getString();
		this.statementString2 = statement2.getString();
		this.ends1 = new int[anonymousClassDeclarations1.size()];
		this.ends2 = new int[anonymousClassDeclarations2.size()];
		Arrays.fill(ends1, UNKNOWN);
		Arrays.fill(ends2, UNKNOWN);
		this.texts1 = new String[anonymousClassDeclarations1.size()];
		this.texts2 = new String[anonymousClassDeclarations2.size()];
	}

	private int end1(int i) {
		if(ends1[i] == UNKNOWN) {
			ends1[i] = statementString1.indexOf(anonymousClassDeclarations1.get(i).toString());
			if(ends1[i] == -1) {
				texts1[i] = StringBasedHeuristics.statementWithoutAnonymous(statement1, anonymousClassDeclarations1.get(i), container1);
			}
		}
		return ends1[i];
	}

	private int end2(int j) {
		if(ends2[j] == UNKNOWN) {
			ends2[j] = statementString2.indexOf(anonymousClassDeclarations2.get(j).toString());
			if(ends2[j] == -1) {
				texts2[j] = StringBasedHeuristics.statementWithoutAnonymous(statement2, anonymousClassDeclarations2.get(j), container2);
			}
		}
		return ends2[j];
	}

	String text1(int i) {
		return end1(i) != -1 ? statementString1.substring(0, ends1[i]) : texts1[i];
	}

	String text2(int j) {
		return end2(j) != -1 ? statementString2.substring(0, ends2[j]) : texts2[j];
	}

	//two prefixes of the statements are equal when they have the same length within the common prefix of the statements
	boolean equalTexts(int i, int j) {
		if(end1(i) != -1 && end2(j) != -1) {
			if(commonPrefixLength == -1) {
				commonPrefixLength = PrefixSuffixUtils.longestCommonPrefix(statementString1, statementString2).length();
			}
			return ends1[i] == ends2[j] && ends1[i] <= commonPrefixLength;
		}
		return text1(i).equals(text2(j));
	}

	//the replacements change a text only where the code they replace occurs in it, i.e., the code of the object literal containing a nested object literal does not occur before it
	boolean replacedCodeInText1(int i, Set<Replacement> replacements, Constants LANG1, Constants LANG2) {
		for(Replacement replacement : replacements) {
			String before = replacedCode(replacement, LANG1, LANG2);
			if(end1(i) != -1) {
				int firstIndex = firstIndices1.computeIfAbsent(before, statementString1::indexOf);
				if(firstIndex != -1 && firstIndex + before.length() <= ends1[i]) {
					return true;
				}
			}
			else if(texts1[i].contains(before)) {
				return true;
			}
		}
		return false;
	}

	private String replacedCode(Replacement replacement, Constants LANG1, Constants LANG2) {
		for(int k=0; k<knownReplacements.size(); k++) {
			if(knownReplacements.get(k) == replacement) {
				return replacedCode.get(k);
			}
		}
		String before = StringBasedHeuristics.replacedCode(replacement, LANG1, LANG2)[0];
		knownReplacements.add(replacement);
		replacedCode.add(before);
		return before;
	}
}
