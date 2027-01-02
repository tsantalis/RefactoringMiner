package org.refactoringminer.test;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;

public class RefactoringPopulator {
	private static final String EXPECTED_PATH = System.getProperty("user.dir") + "/src/test/resources/oracle/";
	private static final String TSE_EXPECTED_PATH = System.getProperty("user.dir") + "/src/test/resources/oracle/tse-dataset/";

	public enum Systems {
		FSE(1), All(2);
		private int value;

		private Systems(int value) {
			this.value = value;
		}

		public int getValue() {
			return value;
		}
	}

	public enum Refactorings {
		MoveMethod(new BigInteger("1")),
		MoveAttribute(new BigInteger("2")),
		InlineMethod(new BigInteger("4")),
		ExtractMethod(new BigInteger("8")),
		PushDownMethod(new BigInteger("16")),
		PushDownAttribute(new BigInteger("32")),
		PullUpMethod(new BigInteger("64")),
		PullUpAttribute(new BigInteger("128")),
		ExtractInterface(new BigInteger("256")),
		ExtractSuperclass(new BigInteger("512")),
		MoveClass(new BigInteger("1024")),
		RenamePackage(new BigInteger("2048")),
		RenameMethod(new BigInteger("4096")),
		ExtractAndMoveMethod(new BigInteger("8192")),
		RenameClass(new BigInteger("16384")),
		MoveSourceFolder(new BigInteger("32768")),
		MoveAndRenameClass(new BigInteger("65536")),
		ExtractVariable(new BigInteger("131072")),
		RenameVariable(new BigInteger("262144")),
		RenameParameter(new BigInteger("524288")),
		RenameAttribute(new BigInteger("1048576")),
		ParameterizeVariable(new BigInteger("2097152")),
		ReplaceVariableWithAttribute(new BigInteger("4194304")),
		MoveAndRenameAttribute(new BigInteger("8388608")),
		ReplaceAttribute(new BigInteger("16777216")),
		InlineVariable(new BigInteger("33554432")),
		ExtractClass(new BigInteger("67108864")),
		ExtractSubclass(new BigInteger("134217728")),
		MergeVariable(new BigInteger("268435456")),
		MergeParameter(new BigInteger("536870912")),
		MergeAttribute(new BigInteger("1073741824")),
		SplitVariable(new BigInteger("2147483648")),
		SplitParameter(new BigInteger("4294967296")),
		SplitAttribute(new BigInteger("8589934592")),
		ChangeReturnType(new BigInteger("17179869184")),
		ChangeVariableType(new BigInteger("34359738368")),
		ChangeParameterType(new BigInteger("68719476736")),
		ChangeAttributeType(new BigInteger("137438953472")),
		ExtractAttribute(new BigInteger("274877906944")),
		MoveAndRenameMethod(new BigInteger("549755813888")),
		MoveAndInlineMethod(new BigInteger("1099511627776")),
		AddMethodAnnotation(new BigInteger("2199023255552")),
		RemoveMethodAnnotation(new BigInteger("4398046511104")),
		ModifyMethodAnnotation(new BigInteger("8796093022208")),
		AddAttributeAnnotation(new BigInteger("17592186044416")),
		RemoveAttributeAnnotation(new BigInteger("35184372088832")),
		ModifyAttributeAnnotation(new BigInteger("70368744177664")),
		AddClassAnnotation(new BigInteger("140737488355328")),
		RemoveClassAnnotation(new BigInteger("281474976710656")),
		ModifyClassAnnotation(new BigInteger("562949953421312")),
		AddParameter(new BigInteger("1125899906842624")),
		RemoveParameter(new BigInteger("2251799813685248")),
		ReorderParameter(new BigInteger("4503599627370496")),
		AddParameterAnnotation(new BigInteger("9007199254740992")),
		RemoveParameterAnnotation(new BigInteger("18014398509481984")),
		ModifyParameterAnnotation(new BigInteger("36028797018963968")),
		AddVariableAnnotation(new BigInteger("72057594037927936")),
		RemoveVariableAnnotation(new BigInteger("144115188075855872")),
		ModifyVariableAnnotation(new BigInteger("288230376151711744")),
		AddThrownExceptionType(new BigInteger("576460752303423488")),
		RemoveThrownExceptionType(new BigInteger("1152921504606846976")),
		ChangeThrownExceptionType(new BigInteger("2305843009213693952")),
		ChangeMethodAccessModifier(new BigInteger("4611686018427387904")),
		ChangeAttributeAccessModifier(new BigInteger("9223372036854775808")),
		EncapsulateAttribute(new BigInteger("18446744073709551616")),
		ParameterizeAttribute(new BigInteger("36893488147419103232")),
		ReplaceAttributeWithVariable(new BigInteger("73786976294838206464")),
		AddMethodModifier(new BigInteger("147573952589676412928")),
		RemoveMethodModifier(new BigInteger("295147905179352825856")),
		AddAttributeModifier(new BigInteger("590295810358705651712")),
		RemoveAttributeModifier(new BigInteger("1180591620717411303424")),
		AddVariableModifier(new BigInteger("2361183241434822606848")),
		AddParameterModifier(new BigInteger("4722366482869645213696")),
		RemoveVariableModifier(new BigInteger("9444732965739290427392")),
		RemoveParameterModifier(new BigInteger("18889465931478580854784")),
		ChangeClassAccessModifier(new BigInteger("37778931862957161709568")),
		AddClassModifier(new BigInteger("75557863725914323419136")),
		RemoveClassModifier(new BigInteger("151115727451828646838272")),
		SplitPackage(new BigInteger("302231454903657293676544")),
		MergePackage(new BigInteger("604462909807314587353088")),
		MovePackage(new BigInteger("1208925819614629174706176")),
		LocalizeParameter(new BigInteger("2417851639229258349412352")),
		ChangeTypeDeclarationKind(new BigInteger("4835703278458516698824704")),
		CollapseHierarchy(new BigInteger("9671406556917033397649408")),
		ReplaceLoopWithPipeline(new BigInteger("19342813113834066795298816")),
		ReplaceAnonymousWithLambda(new BigInteger("38685626227668133590597632")),
		MergeClass(new BigInteger("77371252455336267181195264")),
		InlineAttribute(new BigInteger("154742504910672534362390528")),
		ReplacePipelineWithLoop(new BigInteger("309485009821345068724781056")),
		SplitClass(new BigInteger("618970019642690137449562112")),
		SplitConditional(new BigInteger("1237940039285380274899124224")),
		InvertCondition(new BigInteger("2475880078570760549798248448")),
		MergeConditional(new BigInteger("4951760157141521099596496896")),
		MergeCatch(new BigInteger("9903520314283042199192993792")),
		MergeMethod(new BigInteger("19807040628566084398385987584")),
		SplitMethod(new BigInteger("39614081257132168796771975168")),
		MoveCode(new BigInteger("79228162514264337593543950336")),
		ReplaceAnonymousWithClass(new BigInteger("158456325028528675187087900672")),
		ParameterizeTest(new BigInteger("316912650057057350374175801344")),
		AssertThrows(new BigInteger("633825300114114700748351602688")),
		ReplaceGenericWithDiamond(new BigInteger("1267650600228229401496703205376")),
		TryWithResources(new BigInteger("2535301200456458802993406410752")),
		ReplaceConditionalWithTernary(new BigInteger("5070602400912917605986812821504")),
		AssertTimeout(new BigInteger("10141204801825835211973625643008")),
		ReplaceConditionalWithAssumption(new BigInteger("20282409603651670423947251286016")),
		ExtractFixture(new BigInteger("40564819207303340847894502572032")),
		MoveAnnotation(new BigInteger("81129638414606681695789005144064")),
		MigrateParameterizedTest(new BigInteger("162259276829213363391578010288128")),
		ExtractTypeAlias(new BigInteger("324518553658426726783156020576256")),
		ReplaceAssertionWithAssumption(new BigInteger("649037107316853453566312041152512")),
		ReplaceIgnoreWithAssumption(new BigInteger("1298074214633706907132624082305024")),
		SplitFixture(new BigInteger("2596148429267413814265248164610048")),
		MoveTypeAlias(new BigInteger("5192296858534827628530496329220096")),
		RenameTypeAlias(new BigInteger("10384593717069655257060992658440192")),
		MoveAndRenameTypeAlias(new BigInteger("20769187434139310514121985316880384")),
		ChangeTypeAliasAccessModifier(new BigInteger("41538374868278621028243970633760768")),
		ReplaceMethodWithProperty(new BigInteger("83076749736557242056487941267521536")),
		ReplacePropertyWithMethod(new BigInteger("166153499473114484112975882535043072")),
		ExtractPartialClass(new BigInteger("332306998946228968225951765070086144")),
		InlinePartialClass(new BigInteger("664613997892457936451903530140172288")),
		ReplaceTernaryWithConditional(new BigInteger("1329227995784915872903807060280344576")),
		All(new BigInteger("2658455991569831745807614120560689151"));

		private BigInteger value;

		private Refactorings(BigInteger value) {
			this.value = value;
		}

		public BigInteger getValue() {
			return value;
		}
	}

	public static void feedRefactoringsInstances(BigInteger refactoringsFlag, int systemsFlag, TestBuilder test)
			throws IOException {

		if ((systemsFlag & Systems.FSE.getValue()) > 0) {
			prepareFSERefactorings(test, refactoringsFlag);
		}
	}

	public static void prepareKotlinRefactorings(TestBuilder test, BigInteger flag)
			throws IOException {
		List<Root> roots = getKotlinRefactorings(flag);
		
		for (Root root : roots) {
			test.project(root.repository, "master").atCommit(root.sha1)
					.containsOnly(extractRefactorings(root.refactorings));
		}
	}

	public static void preparePythonRefactorings(TestBuilder test, BigInteger flag)
			throws IOException {
		List<Root> roots = getPythonRefactorings(flag);
		
		for (Root root : roots) {
			test.project(root.repository, "master").atCommit(root.sha1)
					.containsOnly(extractRefactorings(root.refactorings));
		}
	}

	public static void prepareCppRefactorings(TestBuilder test, BigInteger flag)
			throws IOException {
		List<Root> roots = getCppRefactorings(flag);
		
		for (Root root : roots) {
			test.project(root.repository, "master").atCommit(root.sha1)
					.containsOnly(extractRefactorings(root.refactorings));
		}
	}

	public static void prepareCSharpRefactorings(TestBuilder test, BigInteger flag)
			throws IOException {
		List<Root> roots = getCSharpRefactorings(flag);
		
		for (Root root : roots) {
			test.project(root.repository, "master").atCommit(root.sha1)
					.containsOnly(extractRefactorings(root.refactorings));
		}
	}

	public static void prepareRustRefactorings(TestBuilder test, BigInteger flag)
			throws IOException {
		List<Root> roots = getRustRefactorings(flag);
		
		for (Root root : roots) {
			test.project(root.repository, "master").atCommit(root.sha1)
					.containsOnly(extractRefactorings(root.refactorings));
		}
	}

	//the Rust commits are skipped, as the Rust dataset has the same commits with the same labels
	public static void prepareSemJiffRefactorings(TestBuilder test, BigInteger flag)
			throws IOException {
		List<Root> roots = getSemJiffRefactorings(flag);
		Set<String> rustCommits = getRustRefactorings(flag).stream().map(root -> root.sha1).collect(Collectors.toSet());
		
		for (Root root : roots) {
			if (rustCommits.contains(root.sha1))
				continue;
			test.project(root.repository, "master").atCommit(root.sha1)
					.containsOnly(extractRefactorings(root.refactorings));
		}
	}

	public static void prepareJavaScriptRefactorings(TestBuilder test, BigInteger flag)
			throws IOException {
		List<Root> roots = getJavaScriptRefactorings(flag);
		
		for (Root root : roots) {
			test.project(root.repository, "master").atCommit(root.sha1)
					.containsOnly(extractRefactorings(root.refactorings));
		}
	}

	private static void prepareFSERefactorings(TestBuilder test, BigInteger flag)
			throws IOException {
		List<Root> roots = getFSERefactorings(flag);
		
		for (Root root : roots) {
			test.project(root.repository, "master").atCommit(root.sha1)
					.containsOnly(extractRefactorings(root.refactorings));
		}
	}

	public static void feedTSERefactoringInstances(TestBuilder test) throws IOException {
		List<NewRoot> roots = getTSERefactorings();
		for(NewRoot root : roots) {
			test.project(root.repository, "master").atCommit(root.sha1)
					.containsOnly(extractRefactorings(root));
		}
	}

	public static String[] extractRefactorings(NewRoot root) {
		List<String> refactorings = new ArrayList<>();
		for(NewRefactoring ref : root.commonRefactoring) {
			if(ref.validation) {
				refactorings.add(ref.description);
			}
		}
		for(NewRefactoring ref : root.ourApproach) {
			if(ref.validation) {
				refactorings.add(ref.description);
			}
		}
		for(NewRefactoring ref : root.baseline) {
			if(ref.validation) {
				refactorings.add(ref.description);
			}
		}
		String[] array = new String[refactorings.size()];
		return refactorings.toArray(array);
	}

	public static String[] extractRefactorings(List<Refactoring> refactoring) {
		int count = 0;
		for (Refactoring ref : refactoring) {
			if (ref.validation.contains("TP"))
				count++;
		}
		String[] refactorings = new String[count];
		int counter = 0;
		for (Refactoring ref : refactoring) {
			if (ref.validation.contains("TP")) {

				refactorings[counter++] = ref.description;
			}
		}
		return refactorings;
	}

	public static List<String> getDeletedCommits() {
		List<String> deletedCommits = new ArrayList<String>();
		String file = EXPECTED_PATH + "deleted_commits.txt";
		try (BufferedReader br = new BufferedReader(new FileReader(file))) {
			String line;
			while ((line = br.readLine()) != null) {
				String sha1 = line.substring(line.lastIndexOf("/")+1, line.length());
				deletedCommits.add(sha1);
			}
		} catch (FileNotFoundException e) {
			e.printStackTrace();
		} catch (IOException e) {
			e.printStackTrace();
		}
		
		return deletedCommits;
	}

	public static List<NewRoot> getTSERefactorings() throws IOException {
		List<NewRoot> filtered = new ArrayList<>();
		ObjectMapper mapper = new ObjectMapper();
		File dir = new File(TSE_EXPECTED_PATH);
		if(dir.exists()) {
			File[] files = dir.listFiles();
			for(File file : files) {
				Results r = mapper.readValue(file, Results.class);
				filtered.addAll(r.results);
			}
		}
		return filtered;
	}

	public static List<Root> getFSERefactorings(BigInteger flag) throws IOException {
		return getRefactorings(flag, "data.json");
	}

	public static List<Root> getPythonRefactorings(BigInteger flag) throws IOException {
		return getRefactorings(flag, "python-dataset/data.json");
	}

	public static List<Root> getJavaScriptRefactorings(BigInteger flag) throws IOException {
		return getRefactorings(flag, "javascript-dataset/data.json");
	}

	public static List<Root> getCppRefactorings(BigInteger flag) throws IOException {
		return getRefactorings(flag, "cpp-dataset/data.json");
	}

	public static List<Root> getCSharpRefactorings(BigInteger flag) throws IOException {
		return getRefactorings(flag, "csharp-dataset/data.json");
	}

	public static List<Root> getRustRefactorings(BigInteger flag) throws IOException {
		return getRefactorings(flag, "rust-dataset/data.json");
	}

	public static List<Root> getSemJiffRefactorings(BigInteger flag) throws IOException {
		return getRefactorings(flag, "semjiff-dataset/data.json");
	}

	public static List<Root> getKotlinRefactorings(BigInteger flag) throws IOException {
		return getRefactorings(flag, "kotlin-dataset/data.json");
	}

	public static List<Root> getRefactorings(BigInteger flag, String fileName) throws IOException {
		ObjectMapper mapper = new ObjectMapper();

		String jsonFile = EXPECTED_PATH + fileName;

		List<Root> roots = mapper.readValue(new File(jsonFile),
				mapper.getTypeFactory().constructCollectionType(List.class, Root.class));

		List<Root> filtered = new ArrayList<>();
		List<String> deletedCommits = getDeletedCommits();
		for (Root root : roots) {
			if(!deletedCommits.contains(root.sha1)) {
				List<Refactoring> refactorings = new ArrayList<>();
	
				root.refactorings.forEach((refactoring) -> {
					if (isAdded(refactoring, flag))
						refactorings.add(refactoring);
				});
	
				if (refactorings.size() > 0) {
					Root tmp = root;
					tmp.refactorings = refactorings;
					filtered.add(tmp);
				}
			}
		}
		return filtered;
	}

	private static boolean isAdded(Refactoring refactoring, BigInteger flag) {
		try {
			BigInteger value = Enum.valueOf(Refactorings.class, refactoring.type.replace(" ", "")).getValue();
			return value.and(flag).compareTo(BigInteger.ZERO) == 1;

		} catch (Exception e) {
			return false;
		}
	}

	public static void printRefDiffResults(BigInteger flag) {
		Hashtable<String, Tuple> result = new Hashtable<>();
		try {
			List<Root> roots = getFSERefactorings(flag);
			for (Refactorings ref : Refactorings.values()) {
				if (ref == Refactorings.All)
					continue;
				result.put(ref.toString(), new Tuple());
			}
			for (Root root : roots) {
				for (Refactoring ref : root.refactorings) {
					Tuple tuple = result.get(ref.type.replace(" ", ""));
					tuple.totalTruePositives += ref.validation.contains("TP") ? 1 : 0;
					tuple.unknown += ref.validation.equals("UKN") ? 1 : 0;

					if (ref.detectionTools.contains("RefDiff")) {
						tuple.refDiffTruePositives += ref.validation.contains("TP") ? 1 : 0;
						tuple.refDiffFalsePositives += ref.validation.equals("FP") ? 1 : 0;
					}

				}
			}
			Tuple[] tmp = {};
			System.out.println("Total\t" + buildResultMessage(result.values().toArray(tmp)));
			for (String key : result.keySet()) {
				System.out.println(getInitials(key) + "\t" + buildResultMessage(result.get(key)));
			}
		} catch (JsonParseException e) {
			e.printStackTrace();
		} catch (JsonMappingException e) {
			e.printStackTrace();
		} catch (IOException e) {
			e.printStackTrace();
		}
	}

	private static String getInitials(String str) {
		StringBuffer sb = new StringBuffer();
		for (int i = 0; i < str.length(); i++) {
			String character = str.substring(i, i + 1);
			if (character == character.toUpperCase())
				sb.append(character);
		}
		return sb.toString();
	}

	private static String buildResultMessage(Tuple... result) {
		int trueP = 0;
		int total = 0;
		int ukn = 0;
		int falseP = 0;
		for (Tuple res : result) {
			trueP += res.refDiffTruePositives;
			total += res.totalTruePositives;
			ukn += res.unknown;
			falseP += res.refDiffFalsePositives;
		}
		double precision = trueP / (double) (trueP + falseP);
		double recall = trueP / (double) (total);
		try {
			String mainResultMessage = String.format("TP: %2d  FP: %2d  FN: %2d  Unk.: %2d  Prec.: %.3f  Recall: %.3f",
					(int) trueP, (int) falseP, (int) (total - trueP), ukn, precision, recall);
			return mainResultMessage;
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "";
	}

	public static class Tuple {
		public int totalTruePositives;
		public int refDiffTruePositives;
		public int falseNegatives;
		public int unknown;
		public int refDiffFalsePositives;
	}

	public static class Results {
		public List<NewRoot> results;
	}
	public static class NewRoot {
		public String repository;
		public String sha1;
		public String url;
		public List<NewRefactoring> commonRefactoring;
		public List<NewRefactoring> ourApproach;
		public List<NewRefactoring> baseline;
	}
	public static class NewRefactoring {
		public String type;
		public String description;
		public boolean validation;
	}

	public static class Root {
		public int id;
		public String repository;
		public String sha1;
		public String url;
		public String author;
		public String time;
		public List<Refactoring> refactorings;
		public long refDiffExecutionTime;
	}

	public static class Refactoring {
		public String type;
		public String description;
		public String comment;
		public String validation;
		public String detectionTools; 
		public String validators;
		public Purity purity;
	}

	public static class Comment {
		public String refactored;
		public String link;
		public String message;
		public String type;
		public String reportedCase;
	}

	public static class Purity {
		public String purityValue;
		public String purityValidation;
		public String purityComment;
		public String validationComment;
		public int mappingState;
	}
}
