package gr.uom.java.xmi;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.refactoringminer.astDiff.utils.CSharpTreeGenerator;

import gr.uom.java.xmi.CSharpFileProcessor.ParseResult;

/**
 * The code of every branch of the C# #if groups whose branches are all code in their context, as the model sees the C/C++ conditional code (#1218):
 * the lines of the directives of these groups are blanked, and the file is parsed again with the code of all their branches at the same offsets,
 * i.e., #if NET20 void M() {...} #else void M() {...} #endif gives both variants of M, and a group of statements in a body gives the statements of both branches.
 * These are the groups that the AST diff tree places in preproc_if nodes with their inactive branches parsed, so the model and the tree have the same code.
 * The operations and types declared in sibling branches of a group are variants, identified by their enclosing branches, i.e., #if NET20[1].
 */
final class CSharpConditionalCode {
	private static final Pattern CONDITIONAL = Pattern.compile("^[ \\t]*#[ \\t]*if\\b", Pattern.MULTILINE);
	private static final Pattern ERROR_LINE = Pattern.compile("^line (\\d+):");
	//the groups nested in inactive branches are found once the directives around them are blanked, i.e., an #if in the #else of an #if
	private static final int MAX_ROUNDS = 8;

	//the content and parse of the model, and the directive lines of the blanked groups, each group as the [start, end) offsets of the lines of its directives
	record AllBranches(String content, ParseResult result, List<List<int[]>> groups) {}

	private CSharpConditionalCode() {
	}

	static AllBranches allBranches(String content, ParseResult result) {
		List<List<int[]>> blanked = new ArrayList<>();
		if(!result.errors().isEmpty() || !CONDITIONAL.matcher(content).find()) {
			return new AllBranches(content, result, blanked);
		}
		String current = content;
		ParseResult currentResult = result;
		for(int round = 0; round < MAX_ROUNDS; round++) {
			List<List<int[]>> groups = new ArrayList<>(CSharpTreeGenerator.codeGroups(current, currentResult.tokens(), currentResult.parseTree()));
			String nextContent = null;
			ParseResult nextResult = null;
			while(!groups.isEmpty()) {
				nextContent = blank(current, groups);
				nextResult = CSharpFileProcessor.parse(nextContent);
				if(nextResult.errors().isEmpty()) {
					break;
				}
				//the branches that are code alone but not together keep only their active branch,
				//i.e., the items of an array initializer whose first branch has no comma after its last item
				List<List<int[]>> failed = groupsAtErrors(nextContent, nextResult.errors(), groups);
				if(failed.isEmpty()) {
					groups.clear();
				}
				else {
					groups.removeAll(failed);
				}
			}
			if(groups.isEmpty()) {
				break;
			}
			blanked.addAll(groups);
			current = nextContent;
			currentResult = nextResult;
		}
		return new AllBranches(current, currentResult, blanked);
	}

	//the directive lines replaced by spaces, keeping the line breaks, so that the offsets and the lines of the code do not change
	private static String blank(String content, List<List<int[]>> groups) {
		char[] chars = content.toCharArray();
		for(List<int[]> group : groups) {
			for(int[] line : group) {
				for(int i = line[0]; i < line[1]; i++) {
					if(chars[i] != '\n' && chars[i] != '\r') {
						chars[i] = ' ';
					}
				}
			}
		}
		return new String(chars);
	}

	private static List<List<int[]>> groupsAtErrors(String content, List<String> errors, List<List<int[]>> groups) {
		List<Integer> lineStarts = new ArrayList<>();
		lineStarts.add(0);
		for(int i = 0; i < content.length(); i++) {
			if(content.charAt(i) == '\n') {
				lineStarts.add(i + 1);
			}
		}
		List<List<int[]>> failed = new ArrayList<>();
		for(String error : errors) {
			Matcher matcher = ERROR_LINE.matcher(error);
			if(!matcher.find()) {
				continue;
			}
			int line = Integer.parseInt(matcher.group(1));
			if(line < 1 || line > lineStarts.size()) {
				continue;
			}
			int lineStart = lineStarts.get(line - 1);
			int lineEnd = line < lineStarts.size() ? lineStarts.get(line) : content.length();
			for(List<int[]> group : groups) {
				int groupStart = group.get(0)[0];
				int groupEnd = group.get(group.size() - 1)[1];
				if(groupStart < lineEnd && groupEnd >= lineStart && !failed.contains(group)) {
					failed.add(group);
				}
			}
		}
		return failed;
	}

	//the operations and types of the file declared in sibling branches of a group, i.e., void M() {...} in #if NET20 and in its #else,
	//identified by their enclosing branches, as the C/C++ variants
	static void identifyVariants(UMLModel model, String filePath, String content, List<List<int[]>> groups) {
		if(groups.isEmpty()) {
			return;
		}
		List<List<int[]>> sorted = new ArrayList<>(groups);
		sorted.sort(Comparator.comparingInt(group -> group.get(0)[0]));
		List<UMLClass> classes = new ArrayList<>();
		for(UMLClass umlClass : model.getClassList()) {
			if(umlClass.getLocationInfo().getFilePath().equals(filePath)) {
				classes.add(umlClass);
			}
		}
		for(int i = 0; i < classes.size(); i++) {
			for(int j = i + 1; j < classes.size(); j++) {
				UMLClass first = classes.get(i);
				UMLClass second = classes.get(j);
				if(first.getPackageName().equals(second.getPackageName()) && first.getName().equals(second.getName())) {
					List<int[]> branches1 = enclosingBranches(first.getLocationInfo().getStartOffset(), sorted);
					List<int[]> branches2 = enclosingBranches(second.getLocationInfo().getStartOffset(), sorted);
					if(siblingBranches(branches1, branches2)) {
						first.setPreprocessorBranch(branchPath(branches1, sorted, content));
						second.setPreprocessorBranch(branchPath(branches2, sorted, content));
					}
				}
			}
		}
		for(UMLClass umlClass : classes) {
			List<UMLOperation> operations = umlClass.getOperations();
			for(int i = 0; i < operations.size(); i++) {
				for(int j = i + 1; j < operations.size(); j++) {
					UMLOperation first = operations.get(i);
					UMLOperation second = operations.get(j);
					if(sameIdentity(first, second)) {
						List<int[]> branches1 = enclosingBranches(first.getLocationInfo().getStartOffset(), sorted);
						List<int[]> branches2 = enclosingBranches(second.getLocationInfo().getStartOffset(), sorted);
						if(siblingBranches(branches1, branches2)) {
							first.setPreprocessorBranch(branchPath(branches1, sorted, content));
							second.setPreprocessorBranch(branchPath(branches2, sorted, content));
						}
					}
				}
			}
			//the fields and enum constants declared in sibling branches, i.e., #if X int size; #else long size; #endif
			identifyAttributeVariants(umlClass.getAttributes(), sorted, content);
			identifyAttributeVariants(umlClass.getEnumConstants(), sorted, content);
			//the members in a branch, variants or not, whose enclosing branches pair the variants of the other version by their closest branches
			for(UMLOperation operation : operations) {
				List<int[]> branches = enclosingBranches(operation.getLocationInfo().getStartOffset(), sorted);
				if(!branches.isEmpty()) {
					operation.setEnclosingPreprocessorBranch(branchPath(branches, sorted, content));
				}
			}
			for(UMLAttribute attribute : umlClass.getAttributes()) {
				List<int[]> branches = enclosingBranches(attribute.getLocationInfo().getStartOffset(), sorted);
				if(!branches.isEmpty()) {
					attribute.setEnclosingPreprocessorBranch(branchPath(branches, sorted, content));
				}
			}
			for(UMLAttribute attribute : umlClass.getEnumConstants()) {
				List<int[]> branches = enclosingBranches(attribute.getLocationInfo().getStartOffset(), sorted);
				if(!branches.isEmpty()) {
					attribute.setEnclosingPreprocessorBranch(branchPath(branches, sorted, content));
				}
			}
		}
	}

	private static void identifyAttributeVariants(List<? extends UMLAttribute> attributes, List<List<int[]>> sorted, String content) {
		for(int i = 0; i < attributes.size(); i++) {
			for(int j = i + 1; j < attributes.size(); j++) {
				UMLAttribute first = attributes.get(i);
				UMLAttribute second = attributes.get(j);
				if(first.getName().equals(second.getName())) {
					List<int[]> branches1 = enclosingBranches(first.getLocationInfo().getStartOffset(), sorted);
					List<int[]> branches2 = enclosingBranches(second.getLocationInfo().getStartOffset(), sorted);
					if(siblingBranches(branches1, branches2)) {
						first.setPreprocessorBranch(branchPath(branches1, sorted, content));
						second.setPreprocessorBranch(branchPath(branches2, sorted, content));
					}
				}
			}
		}
	}

	private static boolean sameIdentity(UMLOperation first, UMLOperation second) {
		return first.getName().equals(second.getName()) && first.getTypeParameters().size() == second.getTypeParameters().size() &&
				Objects.equals(first.getParameterTypeList(), second.getParameterTypeList());
	}

	//the branches enclosing the offset, from the outermost group to the innermost, each as {group index, branch index}
	private static List<int[]> enclosingBranches(int offset, List<List<int[]>> groups) {
		List<int[]> branches = new ArrayList<>();
		for(int g = 0; g < groups.size(); g++) {
			List<int[]> group = groups.get(g);
			for(int b = 0; b + 1 < group.size(); b++) {
				if(offset >= group.get(b)[1] && offset < group.get(b + 1)[0]) {
					branches.add(new int[] {g, b});
				}
			}
		}
		return branches;
	}

	private static boolean siblingBranches(List<int[]> branches1, List<int[]> branches2) {
		for(int[] branch1 : branches1) {
			for(int[] branch2 : branches2) {
				if(branch1[0] == branch2[0] && branch1[1] != branch2[1]) {
					return true;
				}
			}
		}
		return false;
	}

	//the enclosing branches with the opening directive of their group, i.e., #if !(NET20 || NET35)[1] > #if HAVE_DYNAMIC[0]
	private static String branchPath(List<int[]> branches, List<List<int[]>> groups, String content) {
		StringBuilder sb = new StringBuilder();
		for(int[] branch : branches) {
			if(sb.length() > 0) {
				sb.append(" > ");
			}
			int[] opening = groups.get(branch[0]).get(0);
			String directive = content.substring(opening[0], opening[1]).replaceAll("//.*", " ").replaceAll("\\s+", " ").trim().replaceFirst("^# ", "#");
			sb.append(directive).append("[").append(branch[1]).append("]");
		}
		return sb.toString();
	}
}
