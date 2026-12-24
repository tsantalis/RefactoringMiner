package gr.uom.java.xmi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.UMLPreprocessorStatement.Directive;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.TryStatementObject;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.decomposition.AbstractStatement;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.diff.UMLClassBaseDiff;
import gr.uom.java.xmi.diff.UMLPreprocessorStatementListDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;


class CppFileProcessorTest {
	@Test
	void processesCFunctionDefinitionsIntoModuleOperations() {
		// Exercises the full C parsing path: source text -> CDT AST -> CASTFunctionDefinition -> UMLOperation.
		String filePath = "src/math.c";
		String fileContent = String.join("\n",
				"static inline const char *name(int id, const char *fallback) {",
				"  return fallback;",
				"}",
				"void reset(void) {",
				"}",
				"int sum(int count, ...) {",
				"  return count;",
				"}") + "\n";

		UMLModel model = new UMLModel(Set.of("src"));
		CppFileProcessor processor = new CppFileProcessor(model);

		processor.processCppFile(filePath, fileContent, false);

		assertEquals(1, model.getClassList().size());

		UMLClass moduleClass = model.getClassList().get(0);
		assertEquals("math", moduleClass.getName());
		assertTrue(moduleClass.isModule());

		// The synthetic module class owns top-level C functions because C has no class container.
		List<UMLOperation> operations = moduleClass.getOperations();
		assertEquals(3, operations.size());

		// Verifies function specifiers, pointer return type, and named parameters.
		UMLOperation name = findOperation(operations, "name");
		assertEquals("math", name.getClassName());
		assertTrue(name.isStatic());
		assertTrue(name.isInline());
		assertEquals("const char*", name.getReturnParameter().getType().toString());
		assertEquals(List.of("id", "fallback"), name.getParameterNameList());
		assertEquals(List.of("int", "const char*"), parameterTypeNames(name));
		// Normal parameters should keep their source-level VariableDeclaration for locations and metadata.
		assertTrue(name.getParametersWithoutReturnType().stream()
				.allMatch(parameter -> parameter.getVariableDeclaration() != null));

		// In C, f(void) means there are no input parameters.
		UMLOperation reset = findOperation(operations, "reset");
		assertEquals("math", reset.getClassName());
		assertFalse(reset.isStatic());
		assertFalse(reset.isInline());
		assertEquals("void", reset.getReturnParameter().getType().toString());
		assertEquals(0, reset.getParametersWithoutReturnType().size());

		// C ellipsis varargs are represented with the same synthetic varargs parameter shape used elsewhere.
		UMLOperation sum = findOperation(operations, "sum");
		assertEquals("math", sum.getClassName());
		assertEquals("int", sum.getReturnParameter().getType().toString());
		assertEquals(List.of("count"), sum.getParameterNameList());
		assertEquals(List.of("int"), parameterTypeNames(sum));
		// Only the real C parameter has a VariableDeclaration; the ellipsis varargs parameter is synthetic.
		assertNotNull(sum.getParametersWithoutReturnType().get(0).getVariableDeclaration());
		//assertTrue(sum.getParametersWithoutReturnType().get(1).isVarargs());
	}

	@Test
	void cleansFunctionSpecifiersAndNamesUnnamedCParameters() {
		// Covers a function whose storage specifier must be removed from the UML return type.
		String filePath = "src/api.c";
		String fileContent = String.join("\n",
				"extern unsigned long size(unsigned long) {",
				"  return 0;",
				"}") + "\n";

		UMLModel model = new UMLModel(Set.of("src"));
		CppFileProcessor processor = new CppFileProcessor(model);

		processor.processCppFile(filePath, fileContent, false);

		assertEquals(1, model.getClassList().size());

		UMLClass moduleClass = model.getClassList().get(0);
		assertEquals("api", moduleClass.getName());
		assertTrue(moduleClass.isModule());

		// Unnamed C parameters get stable fallback names like "arg0".
		UMLOperation size = findOperation(moduleClass.getOperations(), "size");
		assertEquals("api", size.getClassName());
		assertFalse(size.isStatic());
		assertFalse(size.isInline());
		assertEquals("unsigned long", size.getReturnParameter().getType().toString());
		assertEquals(List.of("arg0"), size.getParameterNameList());
		assertEquals(List.of("unsigned long"), parameterTypeNames(size));
		// Even unnamed parameters get a VariableDeclaration, with "arg0" used as their stable UML name.
		assertNotNull(size.getParametersWithoutReturnType().get(0).getVariableDeclaration());
	}

	@Test
	void processesCppFunctionDefinitionsIntoNamespaceQualifiedOperations() {
		String filePath = "src/math.cpp";
		String fileContent = String.join("\n",
				"namespace outer {",
				"namespace inner {",
				"static inline int add(int lhs, int rhs) {",
				"  return lhs + rhs;",
				"}",
				"}",
				"}") + "\n";

		UMLModel model = new UMLModel(Set.of("src"));
		CppFileProcessor processor = new CppFileProcessor(model);

		processor.processCppFile(filePath, fileContent, false);

		UMLClass moduleClass = findClass(model.getClassList(), "math");
		assertTrue(moduleClass.isModule());

		UMLOperation add = findOperation(moduleClass.getOperations(), "add");
		assertTrue(add.getClassName().contains("outer.inner"));
		assertTrue(add.isStatic());
		assertTrue(add.isInline());
		assertEquals("int", add.getReturnParameter().getType().toString());
		assertEquals(List.of("lhs", "rhs"), add.getParameterNameList());
		assertEquals(List.of("int", "int"), parameterTypeNames(add));
	}

	@Test
	void processesCppDeclarationsInInactivePreprocessorBlocks() {
		String filePath = "src/features.cpp";
		String fileContent = String.join("\n",
				"#if defined(UNDEFINED_FEATURE)",
				"namespace feature {",
				"struct Matcher {",
				"  bool match() {",
				"    return true;",
				"  }",
				"};",
				"extern \"C\" {",
				"  void inactiveBranch() {",
				"  }",
				"}",
				"}",
				"#endif",
				"void activeBranch() {",
				"}") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);
		UMLClass moduleClass = findClass(model.getClassList(), "features");

		assertEquals(List.of("inactiveBranch", "activeBranch"), moduleClass.getOperations().stream()
				.map(UMLOperation::getName)
				.toList());
		assertEquals(List.of("match"), findClass(model.getClassList(), "Matcher").getOperations().stream()
				.map(UMLOperation::getName)
				.toList());
	}

	@Test
	void processesCatch2ShapedDeclarationsInInactiveCppBlock() {
		String filePath = "tests/SelfTest/UsageTests/Matchers.tests.cpp";
		String fileContent = String.join("\n",
				"#if defined(CATCH_INTERNAL_CONSTEXPR_MATCHERS_ENABLED)",
				"namespace {",
				"struct MatchAllMatcher final : public Catch::Matchers::MatcherGenericBase {",
				"public:",
				"  template <typename Any>",
				"  constexpr bool match(Any&&) const { return true; }",
				"  std::string describe() const override { return {}; }",
				"};",
				"constexpr MatchAllMatcher MatchAll() { return MatchAllMatcher(); }",
				"}",
				"#endif") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);
		UMLClass matcher = findClass(model.getClassList(), "MatchAllMatcher");
		UMLOperation match = findOperation(matcher.getOperations(), "match");

		assertEquals(List.of("Any"), match.getTypeParameterNames());
		assertEquals(1, match.getParameterTypeList().size());
		assertTrue(match.getParameterTypeList().get(0).toString().contains("Any"));
		assertNotNull(findOperation(findClass(model.getClassList(), "Matchers.tests").getOperations(), "MatchAll"));
	}

	@Test
	void namesCatch2TestCasesAfterTheirNames() {
		String filePath = "test/unit/testDocument.cxx";
		String fileContent = String.join("\n",
				"#include \"catch.hpp\"",
				"TEST_CASE(\"Document\", \"[document]\") {",
				"  Document doc;",
				"  SECTION(\"InsertOneLine\") {",
				"    REQUIRE(doc.Length() == 0);",
				"  }",
				"}",
				"SCENARIO(\"Undo\") {",
				"  GIVEN(\"an empty document\") {",
				"    REQUIRE(true);",
				"  }",
				"}") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);
		UMLClass module = findClass(model.getClassList(), "testDocument");
		UMLOperation document = findOperation(module.getOperations(), "Document");
		UMLOperation undo = findOperation(module.getOperations(), "Scenario: Undo");

		assertTrue(document.hasTestAnnotation());
		assertTrue(undo.hasTestAnnotation());
		assertEquals(2, module.getOperations().size());
		// the sections are if statements whose conditions hold their names, with the assertions in their bodies
		assertTrue(document.getBody().getCompositeStatement().getInnerNodes().stream()
				.anyMatch(node -> node.getLocationInfo().getCodeElementType() == CodeElementType.IF_STATEMENT && node.getString().contains("InsertOneLine")));
		assertTrue(document.getBody().getCompositeStatement().getLeaves().stream().anyMatch(leaf -> leaf.getString().contains("REQUIRE(doc.Length() == 0)")));
	}

	@Test
	void processesGoogleTestsIncludedThroughAnotherHeader() {
		String filePath = "modules/imgcodecs/test/test_exif.cpp";
		String fileContent = String.join("\n",
				"#include \"test_precomp.hpp\"",
				"namespace opencv_test {",
				"TEST(Imgcodecs_Exif, exif_orientation) {",
				"  Mat m = imread(path);",
				"  EXPECT_EQ(1, m.rows);",
				"}",
				"}") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);
		UMLOperation test = model.getClassList().stream()
				.flatMap(umlClass -> umlClass.getOperations().stream())
				.filter(operation -> operation.getName().equals("Imgcodecs_Exif_exif_orientation_Test::TestBody"))
				.findFirst()
				.orElseThrow(() -> new AssertionError("Expected the test exif_orientation"));

		assertTrue(test.hasTestAnnotation());
		assertEquals(2, test.getBody().getCompositeStatement().getLeaves().size());
	}

	@Test
	void definesUnknownMacrosInParametersAfterSignaturesAndBetweenSpecifiers() {
		String filePath = "src/dictionary.cpp";
		String fileContent = String.join("\n",
				"#include \"precomp.hpp\"",
				"bool Dictionary::identify(const Mat &bits, CV_OUT int &idx, double rate) const {",
				"  idx = 1;",
				"  return true;",
				"}",
				"static SQLITE_NOINLINE int walk(Walker *w) {",
				"  return 0;",
				"}",
				"int decimate(Iterator* WEBP_RESTRICT const it) {",
				"  return 0;",
				"}",
				"bool SCI_METHOD Document::SetStyleFor(char style) {",
				"  return false;",
				"}",
				"void scalePoint(__inout POINT *point) {",
				"  point->x = 0;",
				"}",
				"struct Body : public ParallelLoopBody {",
				"  void operator()(const Range& range) const CV_OVERRIDE {",
				"    int x = range.start;",
				"  }",
				"};",
				"HRESULT check() {",
				"  HRESULT hr = S_OK;",
				"  return hr;",
				"}") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);
		List<UMLOperation> operations = model.getClassList().stream().flatMap(umlClass -> umlClass.getOperations().stream()).toList();

		assertEquals(List.of("const Mat&", "int&", "double"), parameterTypeNames(findOperation(operations, "Dictionary::identify")));
		assertNotNull(findOperation(operations, "walk"));
		assertEquals(1, findOperation(operations, "decimate").getParameterTypeList().size());
		assertNotNull(findOperation(operations, "Document::SetStyleFor"));
		assertEquals(List.of("POINT*"), parameterTypeNames(findOperation(operations, "scalePoint")));
		assertNotNull(findOperation(operations, "operator ()"));
		// HRESULT is the type of the variable hr, so it is not defined as a macro
		assertEquals("HRESULT", findOperation(operations, "check").getReturnParameter().getType().toString());
	}

	@Test
	void definesAnnotationMacrosAfterTheNamesOfInitializedMembers() {
		// duckdb parallel/pipeline.hpp: CDT reads DUCKDB_GUARDED_BY(lock) = e as a variable of type DUCKDB_GUARDED_BY, which is still a macro
		String filePath = "src/include/duckdb/parallel/pipeline.hpp";
		String fileContent = String.join("\n",
				"#pragma once",
				"class Pipeline {",
				"  shared_ptr<GlobalSourceState> source_state DUCKDB_GUARDED_BY(source_state_lock);",
				"  ExternalInputEventState external_input_event_state DUCKDB_GUARDED_BY(external_input_lock) =",
				"      ExternalInputEventState::NONE;",
				"};") + "\n";

		UMLClass pipeline = findClass(processCppModel(filePath, fileContent).getClassList(), "Pipeline");

		assertEquals(List.of("source_state", "external_input_event_state"), pipeline.getAttributes().stream().map(UMLAttribute::getName).toList());
	}

	@Test
	void parsesAbseilNullabilityQualifiers() {
		// XLA service/gpu/gpu_compiler.cc: the Abseil nullability qualifiers after the pointers of parameters
		String filePath = "xla/service/gpu/gpu_compiler.cc";
		String fileContent = String.join("\n",
				"#include \"absl/status/statusor.h\"",
				"absl::StatusOr<int> InferGpuTopology(se::StreamExecutor* absl_nullable stream_exec, PjRtDevice* absl_nonnull device,",
				"    Options* absl_nullability_unknown options) {",
				"  return 0;",
				"}") + "\n";

		List<UMLOperation> operations = findClass(processCppModel(filePath, fileContent).getClassList(), "gpu_compiler").getOperations();

		assertEquals(List.of("se.StreamExecutor*", "PjRtDevice*", "Options*"), parameterTypeNames(findOperation(operations, "InferGpuTopology")));
	}

	@Test
	void definesFunctionDefiningAndGeneratingMacros() {
		// libwebp dsp/lossless.c: macros of headers that are not available define and generate functions
		String filePath = "src/dsp/lossless.c";
		String fileContent = String.join("\n",
				"#include \"src/dsp/lossless_common.h\"",
				"#define YUV444_FUNC(FUNC_NAME, XSTEP) \\",
				"void FUNC_NAME(const uint8_t* WEBP_RESTRICT y, int len) { \\",
				"  int i; \\",
				"}",
				"YUV444_FUNC(Yuv444ToRgba, 4)",
				"GENERATE_PREDICTOR_ADD(VP8LPredictor2_C, PredictorAdd2_C)",
				"GENERATE_PREDICTOR_ADD(VP8LPredictor3_C, PredictorAdd3_C)",
				"static void Predict(int x) {",
				"  assert(x > 0);",
				"}",
				"WEBP_DSP_INIT_FUNC(VP8LDspInit) {",
				"  assert(1);",
				"  VP8LPredictors[0] = Predict;",
				"}",
				"WEBP_DSP_INIT_STUB(VP8LDspInitMIPS32)") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);
		UMLClass module = findClass(model.getClassList(), "lossless");

		assertTrue(module.getProblemDeclarations().isEmpty());
		assertNotNull(findOperation(module.getOperations(), "Yuv444ToRgba"));
		assertEquals(1, findOperation(module.getOperations(), "Predict").getBody().getCompositeStatement().getLeaves().size());
		// the function defined by WEBP_DSP_INIT_FUNC is named after its argument
		assertEquals(2, findOperation(module.getOperations(), "VP8LDspInit").getBody().getCompositeStatement().getLeaves().size());
	}

	@Test
	void parsesComMethods() {
		// Scintilla win32/SurfaceD2D.cxx: the COM methods with STDMETHODIMP and COM_DECLSPEC_NOTHROW are parsed
		String filePath = "win32/SurfaceD2D.cxx";
		String fileContent = String.join("\n",
				"#include <windows.h>",
				"class BlobInline : public IDWriteInlineObject {",
				"  STDMETHODIMP QueryInterface(REFIID riid, PVOID *ppv) override;",
				"  STDMETHODIMP_(ULONG)AddRef() override;",
				"  COM_DECLSPEC_NOTHROW STDMETHODIMP GetMetrics(DWRITE_INLINE_OBJECT_METRICS *metrics) override;",
				"};",
				"COM_DECLSPEC_NOTHROW HRESULT STDMETHODCALLTYPE BlobInline::GetMetrics(DWRITE_INLINE_OBJECT_METRICS *metrics) {",
				"  return S_OK;",
				"}") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);
		UMLClass blob = findClass(model.getClassList(), "BlobInline");

		// the return types are the types as written, i.e., STDMETHODIMP, whose expansion HRESULT STDMETHODCALLTYPE keeps the declarations parsed
		assertTrue(blob.getProblemDeclarations().isEmpty());
		assertEquals("STDMETHODIMP", findOperation(blob.getOperations(), "QueryInterface").getReturnParameter().getType().toString());
		assertEquals("ULONG", findOperation(blob.getOperations(), "AddRef").getReturnParameter().getType().toString());
		assertEquals("STDMETHODIMP", findOperation(blob.getOperations(), "GetMetrics").getReturnParameter().getType().toString());
	}

	@Test
	void parsesCallsOfUnknownGlobalAndStaticMemberFunctions() {
		// Notepad++ Notepad_plus.cpp: ::MessageBeep(MB_OK); and AutoCompletion::drawAutocomplete(_pEditView); are calls, not declarations
		String filePath = "PowerEditor/src/Notepad_plus.cpp";
		String fileContent = String.join("\n",
				"#include \"Notepad_plus.h\"",
				"void Notepad_plus::activateDoc(ScintillaEditView *_pEditView) {",
				"  ::MessageBeep(MB_OK);",
				"  AutoCompletion::drawAutocomplete(_pEditView);",
				"}") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);
		UMLOperation activateDoc = model.getClassList().stream()
				.flatMap(umlClass -> umlClass.getOperations().stream())
				.filter(operation -> operation.getName().endsWith("activateDoc"))
				.findFirst()
				.orElseThrow(() -> new AssertionError("Expected operation: activateDoc"));
		List<AbstractCodeFragment> leaves = activateDoc.getBody().getCompositeStatement().getLeaves();

		assertEquals(2, leaves.size());
		for(AbstractCodeFragment leaf : leaves) {
			assertTrue(leaf.getVariableDeclarations().isEmpty(), leaf.getString());
			assertEquals(1, leaf.getMethodInvocations().size(), leaf.getString());
		}
	}

	@Test
	void parsesTheInstantiationsOfParameterizedGoogleTests() {
		String filePath = "modules/imgcodecs/test/test_exif.cpp";
		String fileContent = String.join("\n",
				"#include \"test_precomp.hpp\"",
				"TEST_P(Exif, exif_orientation) {",
				"  EXPECT_EQ(1, GetParam());",
				"}",
				"INSTANTIATE_TEST_CASE_P(Imgcodecs, Exif, testing::ValuesIn(exif_files));") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);

		assertTrue(model.getClassList().stream().allMatch(umlClass -> umlClass.getProblemDeclarations().isEmpty()));
	}

	@Test
	void definesStatementMacrosCalledWithoutSemicolon() {
		// SQLite pager.c: IOTRACE((...)) is a statement with or without semicolon, since its definition ends with the semicolon of its call
		String filePath = "src/pager.c";
		String fileContent = String.join("\n",
				"#include \"sqliteInt.h\"",
				"static int pagerUnlockDb(Pager *pPager, int eLock){",
				"  int rc = SQLITE_OK;",
				"  if( isOpen(pPager->fd) ){",
				"    rc = sqlite3OsUnlock(pPager->fd, eLock);",
				"    IOTRACE((\"UNLOCK %p %d\\n\", pPager, eLock))",
				"  }",
				"  IOTRACE((\"PGIN %p\\n\", pPager));",
				"  return rc;",
				"}") + "\n";

		UMLOperation pagerUnlockDb = findOperation(findClass(processCppModel(filePath, fileContent).getClassList(), "pager").getOperations(), "pagerUnlockDb");
		List<AbstractCodeFragment> leaves = pagerUnlockDb.getBody().getCompositeStatement().getLeaves();

		// the call with a semicolon is one statement, without an empty statement for the semicolon after the definition's semicolon
		assertEquals(List.of("int rc = SQLITE_OK;", "rc = sqlite3OsUnlock(pPager->fd, eLock);", "IOTRACE((\"UNLOCK %p %d\\n\", pPager, eLock))",
				"IOTRACE((\"PGIN %p\\n\", pPager));", "return rc;"), leaves.stream().map(leaf -> leaf.getString().strip()).toList());
		assertTrue(leaves.stream().allMatch(leaf -> leaf.getLocationInfo().getCodeElementType() != CodeElementType.EMPTY_STATEMENT));
	}

	@Test
	void definesAttributeMacrosBetweenTheTypesAndTheNamesOfDeclarations() {
		// OpenCV color_lab.cpp: CV_DECL_ALIGNED(16) between float and buf
		String filePath = "modules/imgproc/src/color_lab.cpp";
		String fileContent = String.join("\n",
				"#include \"precomp.hpp\"",
				"void convert(const float* src, int n) {",
				"  float CV_DECL_ALIGNED(16) buf[3*BLOCK_SIZE];",
				"  process(buf, src, n);",
				"}") + "\n";

		UMLOperation convert = findOperation(findClass(processCppModel(filePath, fileContent).getClassList(), "color_lab").getOperations(), "convert");
		List<AbstractCodeFragment> leaves = convert.getBody().getCompositeStatement().getLeaves();

		assertEquals(2, leaves.size());
		assertEquals("buf", leaves.get(0).getVariableDeclarations().get(0).getVariableName());
		assertEquals(1, leaves.get(1).getMethodInvocations().size());
	}

	@Test
	void definesStatementPartMacros() {
		// SQLite: TESTONLY( rc = ) and VVA_ONLY( ... ) are parts of the statements of the test configuration, which the parsed configuration keeps
		String filePath = "src/btree.c";
		String fileContent = String.join("\n",
				"#include \"sqliteInt.h\"",
				"static int moveToRoot(BtCursor *pCur){",
				"  int rc;",
				"  TESTONLY( rc = ) releasePage(pCur->pPage);",
				"  VVA_ONLY( pCur->iPage = 0; )",
				"  return rc;",
				"}") + "\n";

		UMLOperation moveToRoot = findOperation(findClass(processCppModel(filePath, fileContent).getClassList(), "btree").getOperations(), "moveToRoot");
		List<AbstractCodeFragment> leaves = moveToRoot.getBody().getCompositeStatement().getLeaves();

		assertTrue(leaves.stream().anyMatch(leaf -> leaf.getString().contains("releasePage") && leaf.getMethodInvocations().size() == 1));
		assertTrue(leaves.stream().anyMatch(leaf -> leaf.getString().strip().equals("return rc;")));
		assertTrue(findClass(processCppModel(filePath, fileContent).getClassList(), "btree").getProblemDeclarations().isEmpty());
	}

	@Test
	void definesMacrosOnTheirOwnLinesAndCallingConventionMacros() {
		// OpenCV: CV__DNN_INLINE_NS_BEGIN opens a namespace, CV_STDCALL is the calling convention of a pointer to a function
		String filePath = "modules/dnn/src/layer.cpp";
		String fileContent = String.join("\n",
				"#include \"precomp.hpp\"",
				"namespace cv { namespace dnn {",
				"CV__DNN_INLINE_NS_BEGIN",
				"typedef IppStatus (CV_STDCALL *ippiSetFunc)(const void*, void*, int, IppiSize);",
				"int Layer::outputNameToIndex(const String& outputName) {",
				"  return -1;",
				"}",
				"CV__DNN_INLINE_NS_END",
				"}}") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);

		assertTrue(model.getClassList().stream().allMatch(umlClass -> umlClass.getProblemDeclarations().isEmpty()));
		assertTrue(model.getClassList().stream().flatMap(umlClass -> umlClass.getOperations().stream())
				.anyMatch(operation -> operation.getName().endsWith("outputNameToIndex")));
	}

	@Test
	void parsesQtSignalsSlotsAndLoops() {
		// Notepad++ / Qt code: SIGNAL and SLOT are strings, foreach is a range-based for loop, emit owner->f(); is a call
		String filePath = "src/editor.cpp";
		String fileContent = String.join("\n",
				"#include <QObject>",
				"void Editor::setup(Owner *owner) {",
				"  connect(button, SIGNAL(clicked()), this, SLOT(onClick()));",
				"  foreach (QString name, names) {",
				"    add(name);",
				"  }",
				"  emit owner->modify_attempt();",
				"}") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);
		UMLOperation setup = model.getClassList().stream().flatMap(umlClass -> umlClass.getOperations().stream())
				.filter(operation -> operation.getName().endsWith("setup")).findFirst().orElseThrow();

		assertTrue(model.getClassList().stream().allMatch(umlClass -> umlClass.getProblemDeclarations().isEmpty()));
		assertTrue(setup.getBody().getCompositeStatement().getInnerNodes().stream()
				.anyMatch(node -> node.getLocationInfo().getCodeElementType() == CodeElementType.ENHANCED_FOR_STATEMENT));
		assertTrue(setup.getBody().getCompositeStatement().getLeaves().stream()
				.anyMatch(leaf -> leaf.getString().contains("modify_attempt") && leaf.getMethodInvocations().size() == 1));
	}

	@Test
	void parsesWindowsPointerQualifiersInFilesUsingWindowProcedures() {
		// Notepad++ TaskListDlg.cpp: FAR in a cast, in a file including windows.h through its own headers, found at LPARAM
		String filePath = "PowerEditor/src/WinControls/TaskList/TaskListDlg.cpp";
		String fileContent = String.join("\n",
				"#include \"TaskListDlg.h\"",
				"intptr_t CALLBACK TaskListDlg::run_dlgProc(UINT Message, WPARAM wParam, LPARAM lParam) {",
				"  LV_ITEM &lvItem = reinterpret_cast<LV_DISPINFO FAR *>(lParam)->item;",
				"  return lvItem.iItem;",
				"}") + "\n";

		UMLOperation runDlgProc = processCppModel(filePath, fileContent).getClassList().stream().flatMap(umlClass -> umlClass.getOperations().stream())
				.filter(operation -> operation.getName().endsWith("run_dlgProc")).findFirst().orElseThrow();
		List<AbstractCodeFragment> leaves = runDlgProc.getBody().getCompositeStatement().getLeaves();

		assertEquals("lvItem", leaves.get(0).getVariableDeclarations().get(0).getVariableName());
	}

	@Test
	void declaresTheClassesOfVariablesCallingMemberFunctionTemplates() {
		// OpenCV aruco_dictionary.cpp: bits.at<uchar>(row, col) is a call, not comparisons, once Mat declares the member function template at
		String filePath = "modules/objdetect/src/aruco/aruco_dictionary.cpp";
		String fileContent = String.join("\n",
				"#include \"../precomp.hpp\"",
				"namespace cv { namespace aruco {",
				"Mat Dictionary::getByteListFromBits(const Mat &bits) {",
				"  Mat candidateByteList(1, 4, CV_8UC4, Scalar::all(0));",
				"  for(int row = 0; row < bits.rows; row++) {",
				"    candidateByteList.ptr()[0] |= bits.at<uchar>(row, 0);",
				"  }",
				"  return candidateByteList;",
				"}",
				"}}") + "\n";

		UMLOperation getByteList = processCppModel(filePath, fileContent).getClassList().stream().flatMap(umlClass -> umlClass.getOperations().stream())
				.filter(operation -> operation.getName().endsWith("getByteListFromBits")).findFirst().orElseThrow();

		assertTrue(getByteList.getBody().getCompositeStatement().getLeaves().stream()
				.anyMatch(leaf -> leaf.getString().contains("bits.at<uchar>") && leaf.getMethodInvocations().stream().anyMatch(call -> call.getName().equals("at<uchar>"))));
	}

	@Test
	void definesOffsetofAsTheBuiltin() {
		// SQLite: offsetof(type, member) in a C file that does not include stddef.h through a known header
		String filePath = "src/vdbe.c";
		String fileContent = String.join("\n",
				"#include \"sqliteInt.h\"",
				"static void reset(Vdbe *p){",
				"  memset(&p->aOp, 0, sizeof(Vdbe)-offsetof(Vdbe,aOp));",
				"}") + "\n";

		UMLOperation reset = findOperation(findClass(processCppModel(filePath, fileContent).getClassList(), "vdbe").getOperations(), "reset");

		assertEquals(1, reset.getBody().getCompositeStatement().getLeaves().size());
		assertTrue(reset.getBody().getCompositeStatement().getLeaves().get(0).getMethodInvocations().stream().anyMatch(call -> call.getName().equals("memset")));
	}

	@Test
	void definesUnknownMacrosUsedOnlyInBranchesNotTaken() {
		// OpenCV hal/ipp/src/resize_ipp.cpp: CV_OVERRIDE is used only in #ifdef HAVE_IPP_IW, whose problem ended the class early,
		// leaving operator= in the file, while resize.cpp, which uses CV_OVERRIDE in its taken code too, kept it in the class
		String filePath = "hal/ipp/src/resize_ipp.cpp";
		String fileContent = String.join("\n",
				"#include \"ipp_hal_imgproc.hpp\"",
				"#ifdef HAVE_IPP_IW",
				"class ipp_resizeParallel: public cv::ParallelLoopBody",
				"{",
				"public:",
				"    virtual void operator() (const cv::Range& range) const CV_OVERRIDE",
				"    {",
				"        if(!m_ok)",
				"            return;",
				"    }",
				"private:",
				"    volatile bool &m_ok;",
				"    const ipp_resizeParallel& operator= (const ipp_resizeParallel&);",
				"};",
				"#endif") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);
		UMLClass parallel = findClass(model.getClassList(), "ipp_resizeParallel");

		assertNotNull(findOperation(parallel.getOperations(), "operator ="));
		assertTrue(findClass(model.getClassList(), "resize_ipp").getOperations().isEmpty());
	}

	@Test
	void modelsTypedefsOfFunctionsAsTypesAndNotAsFunctions() {
		// OpenCV hal/ipp/src/color_ipp.cpp: typedef IppStatus (CV_STDCALL* ippiGeneralFunc)(...); declares a type of pointers to functions
		String filePath = "hal/ipp/src/color_ipp.cpp";
		String fileContent = String.join("\n",
				"#include \"ipp_hal_imgproc.hpp\"",
				"typedef IppStatus (CV_STDCALL* ippiGeneralFunc)(const void *, int, void *, int, IppiSize);",
				"typedef int (*fp)(int);",
				"typedef void handler_t(int);",
				"typedef int MyInt;",
				"static IppStatus CV_STDCALL ippiSwapChannels_8u_C3C4Rf(const Ipp8u* pSrc, int srcStep) {",
				"  return ippStsNoErr;",
				"}") + "\n";

		UMLClass module = findClass(processCppModel(filePath, fileContent).getClassList(), "color_ipp");

		assertEquals(List.of("ippiSwapChannels_8u_C3C4Rf"), module.getOperations().stream().map(UMLOperation::getName).toList());
		assertEquals(List.of("ippiGeneralFunc", "fp", "handler_t", "MyInt"), module.getAttributes().stream().map(UMLAttribute::getName).toList());
	}

	@Test
	void modelsPointersToFunctionsAsVariablesAndNotAsFunctions() {
		// Linux drivers declare structs of pointers to functions, i.e., struct file_operations { int (*open)(struct inode *, struct file *); ... };
		String filePath = "drivers/char/mydrv.c";
		String fileContent = String.join("\n",
				"struct ops {",
				"  int (*open)(int fd);",
				"  struct page *(*alloc)(unsigned int order);",
				"  void (*tbl[4])(int);",
				"};",
				"static int (*cb)(int);",
				"static struct page *(*page_cb)(void);",
				"void f(int);",
				"int (*g(int))(int);",
				"int (max)(int, int);",
				"static int h(int x) {",
				"  int (*local)(int) = cb;",
				"  return local(x);",
				"}") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);
		UMLClass ops = findClass(model.getClassList(), "ops");
		UMLClass module = findClass(model.getClassList(), "mydrv");

		assertEquals(List.of(), ops.getOperations().stream().map(UMLOperation::getName).toList());
		assertEquals(List.of("open", "alloc", "tbl"), ops.getAttributes().stream().map(UMLAttribute::getName).toList());
		assertEquals(List.of("f", "g", "max", "h"), module.getOperations().stream().map(UMLOperation::getName).toList());
		assertEquals(List.of("cb", "page_cb"), module.getAttributes().stream().map(UMLAttribute::getName).toList());
		assertEquals(List.of("int (*)(int)", "struct page* (*)(unsigned int)"), ops.getAttributes().stream().limit(2).map(a -> a.getType().toString()).toList());
		assertEquals(List.of("x", "local"), module.getOperations().get(3).getAllVariableDeclarations().stream().map(VariableDeclaration::getVariableName).toList());
	}

	@Test
	void keepsCppOperationVariantsOfSiblingPreprocessorBranches() {
		String filePath = "src/platform.cpp";
		String fileContent = String.join("\n",
				"#if defined(UNDEFINED_FEATURE)",
				"int mode() {",
				"  return 1;",
				"}",
				"#else",
				"int mode() {",
				"  return 2;",
				"}",
				"#endif",
				"#if defined(UNDEFINED_FEATURE)",
				"void inactiveOnly() {",
				"}",
				"#endif") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);
		UMLClass moduleClass = findClass(model.getClassList(), "platform");

		// Same-signature definitions in mutually exclusive branches are all kept, each identified by its branch,
		// and inactive declarations without a counterpart are preserved too.
		assertEquals(List.of("mode", "mode", "inactiveOnly"), moduleClass.getOperations().stream()
				.map(UMLOperation::getName)
				.toList());
		List<UMLOperation> modes = siblingVariants(moduleClass.getOperations(), "mode", 2);
		assertTrue(bodyContains(modes.get(1), "return 2"));
		assertNull(findOperation(moduleClass.getOperations(), "inactiveOnly").getPreprocessorBranch());
	}

	@Test
	void identifiesCppOperationVariantsByTheirBranch() {
		String filePath = "src/active-first.cpp";
		String fileContent = String.join("\n",
				"#if 1",
				"int mode() { return 2; }",
				"#else",
				"int mode() { return 1; }",
				"#endif") + "\n";

		List<UMLOperation> modes = findClass(processCppModel(filePath, fileContent).getClassList(), "active-first").getOperations().stream()
				.filter(operation -> operation.getName().equals("mode"))
				.toList();

		assertEquals(2, modes.size());
		assertEquals("#if 1[0]", modes.get(0).getPreprocessorBranch());
		assertEquals("#if 1[1]", modes.get(1).getPreprocessorBranch());
		assertTrue(bodyContains(modes.get(0), "return 2"));
	}

	@Test
	void keepsCppOperationVariantsWhenSiblingBranchParameterNamesDiffer() {
		String filePath = "src/buffer.cpp";
		String fileContent = String.join("\n",
				"#if defined(UNDEFINED_FEATURE)",
				"int total(int c[count]) {",
				"  return 1;",
				"}",
				"#else",
				"int total(int n[count]) {",
				"  return 2;",
				"}",
				"#endif") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);
		UMLClass moduleClass = findClass(model.getClassList(), "buffer");

		// Parameter names differ across sibling branches and appear as substrings of other declarator
		// tokens, but the modeled identity depends only on the parameter type, so both are variants of one function.
		List<UMLOperation> totals = siblingVariants(moduleClass.getOperations(), "total", 2);
		assertTrue(bodyContains(totals.get(1), "return 2"));
	}

	@Test
	void normalizesOnlyTopLevelCvQualifiersInCppOperationIdentity() {
		String filePath = "src/cv-parameters.cpp";
		String fileContent = String.join("\n",
				"#if 0",
				"void value(const int input);",
				"void wrapped(const int (input));",
				"void state(volatile int input);",
				"void pointer(int* const input);",
				"void pointee(const int* input);",
				"#else",
				"void value(int input);",
				"void wrapped(int input);",
				"void state(int input);",
				"void pointer(int* input);",
				"void pointee(int* input);",
				"#endif") + "\n";

		List<UMLOperation> operations = findClass(processCppModel(filePath, fileContent).getClassList(), "cv-parameters").getOperations();

		// Top-level cv-qualifiers do not change the identity, so these are variants of the same function in sibling branches.
		siblingVariants(operations, "value", 2);
		siblingVariants(operations, "wrapped", 2);
		siblingVariants(operations, "state", 2);
		siblingVariants(operations, "pointer", 2);
		// A pointee qualifier changes the identity, so these are different functions with no branch identity.
		List<UMLOperation> pointees = operations.stream().filter(operation -> operation.getName().equals("pointee")).toList();
		assertEquals(2, pointees.size());
		assertTrue(pointees.stream().allMatch(operation -> operation.getPreprocessorBranch() == null));
	}

	@Test
	void keepsAttributesOfCppSiblingClassVariants() {
		String filePath = "src/config.cpp";
		String fileContent = String.join("\n",
				"#if defined(UNDEFINED_FEATURE)",
				"struct Settings {",
				"  int cacheSize;",
				"};",
				"#else",
				"struct Settings {",
				"  long cacheSize;",
				"};",
				"#endif") + "\n";

		List<UMLClass> settingsClasses = classVariants(processCppModel(filePath, fileContent).getClassList(), "Settings", 2);

		assertEquals("int", findAttribute(settingsClasses.get(0).getAttributes(), "cacheSize").getType().toString());
		assertEquals("long", findAttribute(settingsClasses.get(1).getAttributes(), "cacheSize").getType().toString());
	}

	@Test
	void preservesActiveCppVisibilityAcrossInactivePreprocessorAlternatives() {
		String filePath = "src/widget.cpp";
		String fileContent = String.join("\n",
				"class Widget {",
				"#if 1",
				"public:",
				"#else",
				"private:",
				"#endif",
				"  void visible() {",
				"  }",
				"};") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);

		assertEquals(Visibility.PUBLIC, findOperation(findClass(model.getClassList(), "Widget").getOperations(), "visible")
				.getVisibility());
	}

	@Test
	void keepsMembersOfCppSiblingClassVariantsInTheirVariant() {
		String filePath = "src/backend.cpp";
		String fileContent = String.join("\n",
				"#if defined(UNDEFINED_PLATFORM)",
				"struct Backend {",
				"  int common() { return 1; }",
				"  void windowsOnly() {}",
				"};",
				"#else",
				"struct Backend {",
				"  int common() { return 2; }",
				"  void posixOnly() {}",
				"};",
				"#endif") + "\n";

		List<UMLClass> backends = classVariants(processCppModel(filePath, fileContent).getClassList(), "Backend", 2);

		assertEquals("#if defined(UNDEFINED_PLATFORM)[0]", backends.get(0).getPreprocessorBranch());
		assertEquals("#if defined(UNDEFINED_PLATFORM)[1]", backends.get(1).getPreprocessorBranch());
		assertEquals(List.of("common", "windowsOnly"), backends.get(0).getOperations().stream().map(UMLOperation::getName).toList());
		assertEquals(List.of("common", "posixOnly"), backends.get(1).getOperations().stream().map(UMLOperation::getName).toList());
		assertTrue(bodyContains(findOperation(backends.get(0).getOperations(), "common"), "return 1"));
		assertTrue(bodyContains(findOperation(backends.get(1).getOperations(), "common"), "return 2"));
	}

	@Test
	void mergesCppNamespaceSiblingBranchesAtDeclarationGranularity() {
		String filePath = "src/platform.cpp";
		String fileContent = String.join("\n",
				"#if defined(UNDEFINED_PLATFORM)",
				"namespace platform {",
				"  int common() { return 1; }",
				"  void inactiveOnly() {}",
				"}",
				"#else",
				"namespace platform {",
				"  int common() { return 2; }",
				"  void activeOnly() {}",
				"}",
				"#endif") + "\n";

		UMLClass moduleClass = findClass(processCppModel(filePath, fileContent).getClassList(), "platform");
		List<String> operationNames = moduleClass.getOperations().stream()
				.map(UMLOperation::getName)
				.toList();

		assertEquals(4, operationNames.size());
		assertTrue(operationNames.containsAll(List.of("common", "inactiveOnly", "activeOnly")));
		List<UMLOperation> commons = siblingVariants(moduleClass.getOperations(), "common", 2);
		assertEquals(1, commons.stream().filter(operation -> bodyContains(operation, "return 2")).count());
	}

	@Test
	void doesNotReportChangesForCppSiblingCollisionSelfDiff() throws Exception {
		String filePath = "src/platform.cpp";
		String fileContent = String.join("\n",
				"#if defined(UNDEFINED_PLATFORM)",
				"int mode() { return 1; }",
				"struct Settings { int first; };",
				"#else",
				"int mode() { return 2; }",
				"struct Settings { int second; };",
				"#endif") + "\n";

		UMLModelDiff diff = processCppModel(filePath, fileContent).diff(processCppModel(filePath, fileContent));

		assertTrue(diff.getRefactorings().isEmpty());
		assertTrue(diff.getAddedClasses().isEmpty());
		assertTrue(diff.getRemovedClasses().isEmpty());
		assertNotNull(diff.getUMLClassDiff("platform"));
		// Each variant is mapped to the variant of the same branch.
		List<UMLOperationBodyMapper> modeMappers = diff.getUMLClassDiff("platform").getOperationBodyMapperList().stream()
				.filter(mapper -> mapper.getOperation1().getName().equals("mode"))
				.toList();
		assertEquals(2, modeMappers.size());
		assertTrue(modeMappers.stream().allMatch(mapper -> mapper.getOperation1().getPreprocessorBranch() != null &&
				mapper.getOperation1().getPreprocessorBranch().equals(mapper.getOperation2().getPreprocessorBranch())));
	}

	@Test
	void preservesCppDeclarationDefinitionPairAcrossIndependentConditionals() {
		String filePath = "src/platform.cpp";
		String fileContent = String.join("\n",
				"#if 0",
				"int mode();",
				"#endif",
				"#if 1",
				"int mode() { return 2; }",
				"#endif") + "\n";

		List<UMLOperation> modes = findClass(processCppModel(filePath, fileContent).getClassList(), "platform").getOperations().stream()
				.filter(operation -> operation.getName().equals("mode"))
				.toList();

		assertEquals(2, modes.size());
		assertEquals(1, modes.stream().filter(operation -> operation.getBody() == null).count());
		assertEquals(1, modes.stream().filter(operation -> operation.getBody() != null).count());
	}

	@Test
	void keepsCppSiblingVariantsWithinEachClass() {
		String filePath = "src/containers.cpp";
		String fileContent = String.join("\n",
				"class ActiveContainer {",
				"#if 0",
				"  int value() { return 1; }",
				"#else",
				"  int value() { return 2; }",
				"#endif",
				"};",
				"class InactiveOnlyContainer {",
				"#if 0",
				"  int value() { return 3; }",
				"#endif",
				"};") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);
		UMLClass activeContainer = findClass(model.getClassList(), "ActiveContainer");
		UMLClass inactiveOnlyContainer = findClass(model.getClassList(), "InactiveOnlyContainer");

		siblingVariants(activeContainer.getOperations(), "value", 2);
		// The same signature in another class is not a sibling variant.
		assertEquals(1, inactiveOnlyContainer.getOperations().stream().filter(operation -> operation.getName().equals("value")).count());
		assertNull(findOperation(inactiveOnlyContainer.getOperations(), "value").getPreprocessorBranch());
	}

	//a field declared in sibling branches is kept in every branch, and each variant is identified by its enclosing branches, like the variants of the functions
	@Test
	void keepsCppSiblingFieldsAsVariantsAtDeclaratorGranularity() {
		String filePath = "src/fields.cpp";
		String fileContent = String.join("\n",
				"struct Fields {",
				"#if 0",
				"  int shared, inactiveOnly;",
				"#else",
				"  long shared;",
				"#endif",
				"};") + "\n";

		UMLClass fields = findClass(processCppModel(filePath, fileContent).getClassList(), "Fields");
		List<String> attributeNames = fields.getAttributes().stream()
				.map(UMLAttribute::getName)
				.toList();

		assertEquals(3, attributeNames.size());
		assertTrue(attributeNames.contains("inactiveOnly"));
		List<UMLAttribute> shared = fields.getAttributes().stream().filter(attribute -> attribute.getName().equals("shared")).toList();
		assertEquals(List.of("int", "long"), shared.stream().map(attribute -> attribute.getType().toString()).toList());
		assertEquals(List.of("#if 0[0]", "#if 0[1]"), shared.stream().map(UMLAttribute::getPreprocessorBranch).toList());
		//not a variant, but its enclosing branch pairs it with the variants of the other version
		assertNull(findAttribute(fields.getAttributes(), "inactiveOnly").getPreprocessorBranch());
		assertEquals("#if 0[0]", findAttribute(fields.getAttributes(), "inactiveOnly").getEnclosingPreprocessorBranch());
	}

	@Test
	void filtersCppUsingDirectivesInSiblingBranches() {
		String filePath = "src/imports.cpp";
		String fileContent = String.join("\n",
				"#if 0",
				"using namespace shared;",
				"#else",
				"using namespace shared;",
				"#endif") + "\n";

		UMLClass moduleClass = findClass(processCppModel(filePath, fileContent).getClassList(), "imports");

		assertEquals(1, moduleClass.getImportedTypes().stream()
				.filter(umlImport -> umlImport.getName().equals("shared"))
				.count());
	}

	@Test
	void preservesCppSiblingTemplatesWithDifferentTemplateParameters() {
		String filePath = "src/templates.cpp";
		String fileContent = String.join("\n",
				"#if 0",
				"template <typename T>",
				"void configure(int value) {}",
				"#else",
				"template <int N>",
				"void configure(int value) {}",
				"#endif") + "\n";

		List<UMLOperation> configureOperations = findClass(processCppModel(filePath, fileContent).getClassList(), "templates").getOperations().stream()
				.filter(operation -> operation.getName().equals("configure"))
				.toList();

		assertEquals(2, configureOperations.size());
		assertTrue(configureOperations.stream().anyMatch(operation -> operation.getTypeParameterNames().contains("T")));
		assertTrue(configureOperations.stream().anyMatch(operation -> operation.getTypeParameterNames().contains("N")));
	}

	@Test
	void preservesCppSiblingFunctionTemplatesWithDifferentParameterKinds() {
		String filePath = "src/template-kinds.cpp";
		String fileContent = String.join("\n",
				"#if 0",
				"template <typename T>",
				"void configure(int value) {}",
				"#else",
				"template <int T>",
				"void configure(int value) {}",
				"#endif") + "\n";

		long configureCount = findClass(processCppModel(filePath, fileContent).getClassList(), "template-kinds").getOperations().stream()
				.filter(operation -> operation.getName().equals("configure"))
				.count();

		assertEquals(2, configureCount);
	}

	@Test
	void recognizesCppFunctionTemplateVariantsAcrossParameterRenames() {
		String filePath = "src/template-renames.cpp";
		String fileContent = String.join("\n",
				"#if 0",
				"template <typename _Tp>",
				"int configure(_Tp value) { return 1; }",
				"#else",
				"template <typename _Up>",
				"int configure(_Up value) { return 2; }",
				"#endif") + "\n";

		List<UMLOperation> configureOperations = findClass(processCppModel(filePath, fileContent).getClassList(), "template-renames").getOperations().stream()
				.filter(operation -> operation.getName().equals("configure"))
				.toList();

		// Renamed template parameters do not change the identity, so both are variants of one function template.
		assertEquals(2, configureOperations.size());
		assertEquals(2, configureOperations.stream().map(UMLOperation::getPreprocessorBranch).filter(Objects::nonNull).distinct().count());
	}

	@Test
	void preservesCppFunctionTemplatesWhenNamedParametersOccupyDifferentPositions() {
		String filePath = "src/template-positions.cpp";
		String fileContent = String.join("\n",
				"#if 0",
				"template <typename T, typename>",
				"void configure(T value) {}",
				"#else",
				"template <typename, typename U>",
				"void configure(U value) {}",
				"#endif") + "\n";

		long configureCount = findClass(processCppModel(filePath, fileContent).getClassList(), "template-positions").getOperations().stream()
				.filter(operation -> operation.getName().equals("configure"))
				.count();

		assertEquals(2, configureCount);
	}

	@Test
	void preservesCppSiblingClassTemplatesWithDifferentTemplateParameters() {
		String filePath = "src/template-classes.cpp";
		String fileContent = String.join("\n",
				"#if 0",
				"template <typename T>",
				"struct Box { T inactiveOnly(); };",
				"#else",
				"template <int N>",
				"struct Box { int activeOnly(); };",
				"#endif") + "\n";

		List<UMLClass> boxes = processCppModel(filePath, fileContent).getClassList().stream()
				.filter(umlClass -> umlClass.getName().equals("Box") || umlClass.getName().endsWith(".Box"))
				.toList();

		assertEquals(2, boxes.size());
		assertTrue(boxes.stream().anyMatch(umlClass -> umlClass.getTypeParameterNames().contains("T")));
		assertTrue(boxes.stream().anyMatch(umlClass -> umlClass.getTypeParameterNames().contains("N")));
	}

	@Test
	void keepsAlphaRenamedCppClassTemplatesSeparateWithoutMixingMemberTypes() {
		String filePath = "src/renamed-template-classes.cpp";
		String fileContent = String.join("\n",
				"#if 0",
				"template <typename U>",
				"struct Box { U inactiveValue; };",
				"#else",
				"template <typename T>",
				"struct Box { T activeValue; };",
				"#endif") + "\n";

		List<UMLClass> boxes = processCppModel(filePath, fileContent).getClassList().stream()
				.filter(umlClass -> umlClass.getName().equals("Box") || umlClass.getName().endsWith(".Box"))
				.toList();

		assertEquals(2, boxes.size());
		assertEquals("U", findAttribute(boxes.stream()
				.filter(umlClass -> umlClass.getTypeParameterNames().contains("U"))
				.findFirst().orElseThrow().getAttributes(), "inactiveValue").getType().toString());
		assertEquals("T", findAttribute(boxes.stream()
				.filter(umlClass -> umlClass.getTypeParameterNames().contains("T"))
				.findFirst().orElseThrow().getAttributes(), "activeValue").getType().toString());
	}

	@Test
	void keepsVisibilityStateSeparateAcrossCppClassVariants() {
		String filePath = "src/access.cpp";
		String fileContent = String.join("\n",
				"#if 0",
				"struct Access {",
				"public:",
				"  void inactiveOnly();",
				"};",
				"#else",
				"struct Access {",
				"private:",
				"  void activeOnly();",
				"};",
				"#endif") + "\n";

		List<UMLClass> variants = classVariants(processCppModel(filePath, fileContent).getClassList(), "Access", 2);

		assertEquals(Visibility.PUBLIC, findOperation(variants.get(0).getOperations(), "inactiveOnly").getVisibility());
		assertEquals(Visibility.PRIVATE, findOperation(variants.get(1).getOperations(), "activeOnly").getVisibility());
	}

	@Test
	void usesPrivateDefaultVisibilityForCppClassVariant() {
		String filePath = "src/class-access.cpp";
		String fileContent = String.join("\n",
				"#if 0",
				"class Access {",
				"  void inactiveOnly();",
				"};",
				"#else",
				"class Access {",
				"public:",
				"  void activeOnly();",
				"};",
				"#endif") + "\n";

		List<UMLClass> variants = classVariants(processCppModel(filePath, fileContent).getClassList(), "Access", 2);

		assertEquals(Visibility.PRIVATE, findOperation(variants.get(0).getOperations(), "inactiveOnly").getVisibility());
		assertEquals(Visibility.PUBLIC, findOperation(variants.get(1).getOperations(), "activeOnly").getVisibility());
	}

	@Test
	void keepsDefaultVisibilitySpecificToEachCppCompositeVariant() {
		String filePath = "src/mixed-composite-access.cpp";
		String fileContent = String.join("\n",
				"#if 0",
				"struct Access {",
				"  void inactiveOnly();",
				"};",
				"#else",
				"class Access {",
				"public:",
				"  void activeOnly();",
				"};",
				"#endif") + "\n";

		List<UMLClass> variants = classVariants(processCppModel(filePath, fileContent).getClassList(), "Access", 2);

		assertEquals(Visibility.PUBLIC, findOperation(variants.get(0).getOperations(), "inactiveOnly").getVisibility());
		assertEquals(Visibility.PUBLIC, findOperation(variants.get(1).getOperations(), "activeOnly").getVisibility());
	}

	@Test
	void namesUnnamedEnumsAndKeepsVariablesOfTypeDefinitions() {
		// B-021: linux de0d3dc0e8 atari_pamsnet.c enum {UNKNOWN1=3, READPKT=8, ...}; and static struct nic_pkt_s {...} *nic_packet = 0;
		String filePath = "drivers/net/types.c";
		String fileContent = String.join("\n",
				"enum {UNKNOWN1=3, READPKT=8, UNKNOWN2};",
				"typedef enum {T1, T2} T;",
				"enum {V1, V2} v;",
				"static struct nic_pkt_s {",
				"	unsigned char buffer[2048];",
				"} *nic_packet = 0;",
				"typedef struct { int y; } TS;",
				"#ifdef X",
				"enum E {A, B};",
				"#else",
				"enum E {A, C};",
				"#endif") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);

		assertEquals(List.of("UNKNOWN1", "READPKT", "UNKNOWN2"), findClass(model.getClassList(), "UNKNOWN1").getEnumConstants().stream().map(UMLEnumConstant::getName).toList());
		assertEquals(List.of("T1", "T2"), findClass(model.getClassList(), "T").getEnumConstants().stream().map(UMLEnumConstant::getName).toList());
		assertEquals(List.of("V1", "V2"), findClass(model.getClassList(), "v").getEnumConstants().stream().map(UMLEnumConstant::getName).toList());
		UMLClass module = model.getClassList().stream().filter(UMLClass::isModule).findFirst().orElseThrow();
		assertEquals(List.of("v", "nic_packet"), module.getAttributes().stream().map(UMLAttribute::getName).toList());
		assertEquals("struct nic_pkt_s*", findAttribute(module.getAttributes(), "nic_packet").getType().toString());
		assertTrue(findAttribute(module.getAttributes(), "nic_packet").isStatic());
		List<UMLClass> enums = classVariants(model.getClassList(), "E", 2);
		assertEquals(List.of("A", "B"), enums.get(0).getEnumConstants().stream().map(UMLEnumConstant::getName).toList());
		assertEquals(List.of("A", "C"), enums.get(1).getEnumConstants().stream().map(UMLEnumConstant::getName).toList());
	}

	@Test
	void preservesCppSiblingMemberFunctionsWithDifferentCvAndRefQualifiers() {
		String filePath = "src/qualified-members.cpp";
		String fileContent = String.join("\n",
				"#if 0",
				"struct Reader {",
				"  int value() const;",
				"  int access() &;",
				"};",
				"#else",
				"struct Reader {",
				"  int value();",
				"  int access() &&;",
				"};",
				"#endif") + "\n";

		List<UMLClass> readers = classVariants(processCppModel(filePath, fileContent).getClassList(), "Reader", 2);

		for(UMLClass reader : readers) {
			assertEquals(1, reader.getOperations().stream().filter(operation -> operation.getName().equals("value")).count());
			assertEquals(1, reader.getOperations().stream().filter(operation -> operation.getName().equals("access")).count());
		}
	}

	@Test
	void preservesCppSiblingDeclarationsWhenNoBranchIsActive() {
		String filePath = "src/unselected.cpp";
		String fileContent = String.join("\n",
				"#if defined(UNDEFINED_A)",
				"void mode();",
				"#elif defined(UNDEFINED_B)",
				"void mode();",
				"#endif") + "\n";

		long modeCount = findClass(processCppModel(filePath, fileContent).getClassList(), "unselected").getOperations().stream()
				.filter(operation -> operation.getName().equals("mode"))
				.count();

		assertEquals(2, modeCount);
	}

	@Test
	void recognizesCppOperationVariantsWhenOnlyDefaultArgumentDiffers() {
		String filePath = "src/defaults.cpp";
		String fileContent = String.join("\n",
				"#if 0",
				"void configure(int value = 1);",
				"#else",
				"void configure(int value = 2);",
				"#endif") + "\n";

		List<UMLOperation> configureOperations = findClass(processCppModel(filePath, fileContent).getClassList(), "defaults").getOperations().stream()
				.filter(operation -> operation.getName().equals("configure"))
				.toList();

		// Default arguments do not change the identity, so both declarations are variants of one function.
		assertEquals(2, configureOperations.size());
		assertEquals(2, configureOperations.stream().map(UMLOperation::getPreprocessorBranch).filter(Objects::nonNull).distinct().count());
		assertTrue(configureOperations.get(1).getActualSignature().contains("= 2"));
	}

	@Test
	void prefersActiveCppAliasOverInactiveSiblingBranch() {
		String filePath = "src/conditional-alias.cpp";
		String fileContent = String.join("\n",
				"#if 0",
				"using Size = int;",
				"#else",
				"using Size = long;",
				"#endif") + "\n";

		List<UMLTypeAlias> aliases = findClass(processCppModel(filePath, fileContent).getClassList(), "conditional-alias").getTypeAliasList().stream()
				.filter(alias -> alias.getNonQualifiedName().equals("Size"))
				.toList();

		assertEquals(1, aliases.size());
		assertEquals("long", aliases.get(0).getRightType().toString());
	}

	@Test
	void processesCppClassesUnderNamespaces() {
		String filePath = "src/widgets.cpp";
		String fileContent = String.join("\n",
				"namespace outer {",
				"namespace inner {",
				"class Widget {",
				"public:",
				"  int value() {",
				"    return 1;",
				"  }",
				"};",
				"}",
				"}") + "\n";

		UMLModel model = new UMLModel(Set.of("src"));
		CppFileProcessor processor = new CppFileProcessor(model);

		processor.processCppFile(filePath, fileContent, false);

		UMLClass widget = findClass(model.getClassList(), "Widget");
		assertTrue(widget.getPackageName().contains("outer.inner"));

		UMLOperation value = findOperation(widget.getOperations(), "value");
		assertTrue(value.getClassName().contains("outer.inner"));
		assertTrue(value.getClassName().contains("Widget"));
	}

	@Test
	void appliesCppVisibilityLabelsToFunctionDefinitions() {
		String filePath = "src/widget.cpp";
		String fileContent = String.join("\n",
				"class Widget {",
				"public:",
				"  int visible() {",
				"    return 1;",
				"  }",
				"protected:",
				"  int inherited() {",
				"    return 2;",
				"  }",
				"private:",
				"  int hidden() {",
				"    return 3;",
				"  }",
				"};") + "\n";

		UMLModel model = new UMLModel(Set.of("src"));
		CppFileProcessor processor = new CppFileProcessor(model);

		processor.processCppFile(filePath, fileContent, false);

		UMLClass widget = findClass(model.getClassList(), "Widget");
		assertEquals(Visibility.PUBLIC, findOperation(widget.getOperations(), "visible").getVisibility());
		assertEquals(Visibility.PROTECTED, findOperation(widget.getOperations(), "inherited").getVisibility());
		assertEquals(Visibility.PRIVATE, findOperation(widget.getOperations(), "hidden").getVisibility());
	}

	@Test
	void processesCppRangeBasedForStatementsAsEnhancedForStatements() {
		String filePath = "src/ranges.cpp";
		String fileContent = String.join("\n",
				"void visit() {",
				"  int values[3] = {1, 2, 3};",
				"  for (int value : values) {",
				"    value += 1;",
				"  }",
				"}") + "\n";

		UMLModel model = new UMLModel(Set.of("src"));
		CppFileProcessor processor = new CppFileProcessor(model);

		processor.processCppFile(filePath, fileContent, false);

		UMLClass moduleClass = findClass(model.getClassList(), "ranges");
		UMLOperation testedOperation = findOperation(moduleClass.getOperations(), "visit");

		List<CompositeStatementObject> enhancedForStatements = testedOperation.getBody().getCompositeStatement().getInnerNodes().stream()
				.filter(statement -> statement.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT))
				.toList();
		assertEquals(1, enhancedForStatements.size());

		CompositeStatementObject enhancedFor = enhancedForStatements.get(0);
		assertEquals(List.of("value"), enhancedFor.getVariableDeclarations().stream()
				.map(VariableDeclaration::getVariableName)
				.toList());
		assertTrue(enhancedFor.getExpressions().stream()
				.anyMatch(expression -> expression.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT_EXPRESSION)));

		AbstractCodeFragment loopBodyStatement = enhancedFor.getLeaves().stream()
				.filter(statement -> statement.getString().contains("value += 1"))
				.findFirst()
				.orElseThrow(() -> new AssertionError("Expected range-for body statement"));
		assertTrue(testedOperation.getVariableDeclarationsInScope(loopBodyStatement.getLocationInfo()).stream()
				.anyMatch(variableDeclaration -> variableDeclaration.getVariableName().equals("value")));
	}

	@Test
	void processesCppTryStatementsWithCatchClauses() {
		String filePath = "src/errors.cpp";
		String fileContent = String.join("\n",
				"void handle() {",
				"  try {",
				"    risky();",
				"  } catch (const int& ex) {",
				"    recover(ex);",
				"  }",
				"}") + "\n";

		UMLModel model = new UMLModel(Set.of("src"));
		CppFileProcessor processor = new CppFileProcessor(model);

		processor.processCppFile(filePath, fileContent, false);

		UMLClass moduleClass = findClass(model.getClassList(), "errors");
		UMLOperation testedOperation = findOperation(moduleClass.getOperations(), "handle");

		List<CompositeStatementObject> tryStatements = testedOperation.getBody().getCompositeStatement().getInnerNodes().stream()
				.filter(statement -> statement.getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT))
				.toList();
		assertEquals(1, tryStatements.size());
		TryStatementObject tryStatement = (TryStatementObject) tryStatements.get(0);

		List<CompositeStatementObject> catchClauses = testedOperation.getBody().getCompositeStatement().getInnerNodes().stream()
				.filter(statement -> statement.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE))
				.toList();
		assertEquals(1, catchClauses.size());

		CompositeStatementObject catchClause = catchClauses.get(0);
		assertEquals(List.of(catchClause), tryStatement.getCatchClauses());
		assertTrue(catchClause.getTryContainer().isPresent());
		assertSame(tryStatement, catchClause.getTryContainer().get());
		assertEquals(List.of("ex"), catchClause.getVariableDeclarations().stream()
				.map(VariableDeclaration::getVariableName)
				.toList());

		AbstractCodeFragment catchBodyStatement = catchClause.getLeaves().stream()
				.filter(statement -> statement.getString().contains("recover"))
				.findFirst()
				.orElseThrow(() -> new AssertionError("Expected catch body statement"));
		assertTrue(testedOperation.getVariableDeclarationsInScope(catchBodyStatement.getLocationInfo()).stream()
				.anyMatch(variableDeclaration -> variableDeclaration.getVariableName().equals("ex")));
	}

	@Test
	void scopesCppControlStatementDeclarationsToTheirBodies() {
		String filePath = "src/controls.cpp";
		String fileContent = String.join("\n",
				"void controls() {",
				"  if (int flag = 1) {",
				"    flag += 1;",
				"  }",
				"  while (int item = 1) {",
				"    item += 1;",
				"    break;",
				"  }",
				"  switch (int code = 1) {",
				"    case 1:",
				"      code += 1;",
				"      break;",
				"  }",
				"  for (int i = 0; int keep = i < 1; ++i) {",
				"    keep += 1;",
				"  }",
				"}") + "\n";

		UMLModel model = new UMLModel(Set.of("src"));
		CppFileProcessor processor = new CppFileProcessor(model);

		processor.processCppFile(filePath, fileContent, false);

		UMLClass moduleClass = findClass(model.getClassList(), "controls");
		UMLOperation controls = findOperation(moduleClass.getOperations(), "controls");

		assertVariableInScope(controls, "flag += 1", "flag");
		assertVariableInScope(controls, "item += 1", "item");
		assertVariableInScope(controls, "code += 1", "code");
		assertVariableInScope(controls, "keep += 1", "keep");
		assertVariableInScope(controls, "keep += 1", "i");
	}

	@Test
	void skipsUnnamedCppNonTypeTemplateParameters() {
		String filePath = "src/templates.cpp";
		String fileContent = String.join("\n",
				"template <int>",
				"class Buffer {};",
				"template <int>",
				"int fixed() {",
				"  return 1;",
				"}") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);

		UMLClass buffer = findClass(model.getClassList(), "Buffer");
		assertTrue(buffer.getTypeParameters().isEmpty());

		UMLOperation fixed = findOperation(findClass(model.getClassList(), "templates").getOperations(), "fixed");
		assertTrue(fixed.getTypeParameters().isEmpty());
	}

	@Test
	void processesCppAliasDeclarations() {
		String filePath = "src/aliases.cpp";
		String fileContent = String.join("\n",
				"using Distance = unsigned long;",
				"class Box {",
				"public:",
				"  using Size = int;",
				"};") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);

		UMLTypeAlias distance = findTypeAlias(findClass(model.getClassList(), "aliases"), "Distance");
		assertEquals("unsigned long", distance.getRightType().toString());
		assertEquals(CodeElementType.TYPE_ALIAS, distance.getLocationInfo().getCodeElementType());

		UMLTypeAlias size = findTypeAlias(findClass(model.getClassList(), "Box"), "Size");
		assertEquals("int", size.getRightType().toString());
		assertEquals(CodeElementType.TYPE_ALIAS, size.getLocationInfo().getCodeElementType());
	}

	@Test
	void processesCppTemplateAliasDeclarations() {
		String filePath = "src/templates.cpp";
		String fileContent = String.join("\n",
				"template <typename T>",
				"using Vec = std::vector<T>;") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);

		UMLTypeAlias vec = findTypeAlias(findClass(model.getClassList(), "templates"), "Vec");
		assertEquals("std.vector<T>", vec.getRightType().toString());
		assertEquals("typealias Vec<T> = std.vector<T>", vec.toString());
	}

	@Test
	void processesCppVariableTemplateDeclarations() {
		String filePath = "src/templates.cpp";
		String fileContent = String.join("\n",
				"template <typename T>",
				"constexpr T pi = T(3.1415926535897932385);",
				"template <typename T, int N>",
				"T scaled = T(N);") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);
		UMLClass moduleClass = findClass(model.getClassList(), "templates");

		UMLAttribute pi = findAttribute(moduleClass.getAttributes(), "pi");
		assertEquals("T", pi.getType().toString());
		assertEquals(List.of("T"), pi.getTypeParameterNames());
		assertEquals("public pi : T", pi.toString());

		UMLAttribute scaled = findAttribute(moduleClass.getAttributes(), "scaled");
		assertEquals("T", scaled.getType().toString());
		assertEquals(List.of("T", "N"), scaled.getTypeParameterNames());
		assertEquals("public scaled : T", scaled.toString());
	}

	@Test
	void processesCppStructuredBindingDeclarations() {
		String filePath = "src/bindings.cpp";
		String fileContent = String.join("\n",
				"struct Point {",
				"  int x;",
				"  int y;",
				"};",
				"Point point;",
				"auto [left, right] = point;") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);
		UMLClass moduleClass = findClass(model.getClassList(), "bindings");

		UMLAttribute left = findAttribute(moduleClass.getAttributes(), "left");
		assertEquals("auto", left.getType().toString());
		assertEquals(CodeElementType.FIELD_DECLARATION, left.getLocationInfo().getCodeElementType());

		UMLAttribute right = findAttribute(moduleClass.getAttributes(), "right");
		assertEquals("auto", right.getType().toString());
		assertEquals(CodeElementType.FIELD_DECLARATION, right.getLocationInfo().getCodeElementType());
	}

	@Test
	void processesCppUsingDirectivesAsImports() {
		String filePath = "src/usings.cpp";
		String fileContent = String.join("\n",
				"using namespace std;",
				"using std::string;",
				"namespace fs = std::filesystem;",
				"namespace local {",
				"  using namespace outer::inner;",
				"  using outer::inner::Thing;",
				"  namespace rng = std::ranges;",
				"}") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);
		UMLClass moduleClass = findClass(model.getClassList(), "usings");

		UMLImport moduleImport = findImport(moduleClass, "std");
		assertTrue(moduleImport.isOnDemand());
		assertFalse(moduleImport.isStatic());
		assertEquals(CodeElementType.IMPORT_DECLARATION, moduleImport.getLocationInfo().getCodeElementType());

		UMLImport usingDeclarationImport = findImport(moduleClass, "std.string");
		assertFalse(usingDeclarationImport.isOnDemand());
		assertFalse(usingDeclarationImport.isStatic());
		assertEquals(CodeElementType.IMPORT_DECLARATION, usingDeclarationImport.getLocationInfo().getCodeElementType());

		UMLImport namespaceAliasImport = findImport(moduleClass, "std.filesystem");
		assertFalse(namespaceAliasImport.isOnDemand());
		assertFalse(namespaceAliasImport.isStatic());
		assertEquals(CodeElementType.IMPORT_DECLARATION, namespaceAliasImport.getLocationInfo().getCodeElementType());

		UMLImport namespaceImport = findImport(moduleClass, "outer.inner");
		assertTrue(namespaceImport.isOnDemand());
		assertFalse(namespaceImport.isStatic());
		assertEquals(CodeElementType.IMPORT_DECLARATION, namespaceImport.getLocationInfo().getCodeElementType());

		UMLImport namespaceUsingDeclarationImport = findImport(moduleClass, "outer.inner.Thing");
		assertFalse(namespaceUsingDeclarationImport.isOnDemand());
		assertFalse(namespaceUsingDeclarationImport.isStatic());
		assertEquals(CodeElementType.IMPORT_DECLARATION, namespaceUsingDeclarationImport.getLocationInfo().getCodeElementType());

		UMLImport nestedNamespaceAliasImport = findImport(moduleClass, "std.ranges");
		assertFalse(nestedNamespaceAliasImport.isOnDemand());
		assertFalse(nestedNamespaceAliasImport.isStatic());
		assertEquals(CodeElementType.IMPORT_DECLARATION, nestedNamespaceAliasImport.getLocationInfo().getCodeElementType());
	}

	@Test
	void processesCppLinkageSpecificationDeclarations() {
		String filePath = "src/linkage.cpp";
		String fileContent = String.join("\n",
				"extern \"C\" {",
				"  int declared(int value);",
				"  int defined(int value) {",
				"    return value;",
				"  }",
				"}",
				"extern \"C\" int single(int value);") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);
		UMLClass moduleClass = findClass(model.getClassList(), "linkage");

		UMLOperation declared = findOperation(moduleClass.getOperations(), "declared");
		assertEquals("int", declared.getReturnParameter().getType().toString());
		assertEquals(List.of("value"), declared.getParameterNameList());

		UMLOperation defined = findOperation(moduleClass.getOperations(), "defined");
		assertEquals("int", defined.getReturnParameter().getType().toString());
		assertNotNull(defined.getBody());

		UMLOperation single = findOperation(moduleClass.getOperations(), "single");
		assertEquals("int", single.getReturnParameter().getType().toString());
		assertEquals(List.of("value"), single.getParameterNameList());
	}

	@Test
	void processesCppTemplateSpecializations() {
		String filePath = "src/templates.cpp";
		String fileContent = String.join("\n",
				"template <typename T>",
				"class Box {",
				"public:",
				"  T value(T input) {",
				"    return input;",
				"  }",
				"};",
				"template <>",
				"class Box<int> {",
				"public:",
				"  int value(int input) {",
				"    return input + 1;",
				"  }",
				"};",
				"template <typename T>",
				"T identity(T value) {",
				"  return value;",
				"}",
				"template <>",
				"int identity<int>(int value) {",
				"  return value + 1;",
				"}") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);

		UMLClass specializedBox = model.getClassList().stream()
				.filter(umlClass -> umlClass.getName().contains("Box<int>"))
				.findFirst()
				.orElseThrow(() -> new AssertionError("Expected specialized class"));
		assertTrue(specializedBox.getActualSignature().contains("class Box<int>"));
		assertTrue(specializedBox.getTypeParameters().isEmpty());
		assertEquals("int", findOperation(specializedBox.getOperations(), "value").getReturnParameter().getType().toString());

		UMLOperation specializedIdentity = findClass(model.getClassList(), "templates").getOperations().stream()
				.filter(operation -> operation.getActualSignature() != null && operation.getActualSignature().contains("<int>"))
				.findFirst()
				.orElseThrow(() -> new AssertionError("Expected specialized function"));
		assertTrue(specializedIdentity.getActualSignature().contains("identity<int>"));
		assertTrue(specializedIdentity.getTypeParameters().isEmpty());
		assertEquals("int", specializedIdentity.getReturnParameter().getType().toString());
	}

	@Test
	void processesCppTemplateExplicitInstantiation() {
		String filePath = "src/templates.cpp";
		String fileContent = String.join("\n",
				"template <typename T>",
				"T identity(T value) {",
				"  return value;",
				"}",
				"template int identity<int>(void);") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);

		UMLOperation instantiatedIdentity = findClass(model.getClassList(), "templates").getOperations().stream()
				.filter(operation -> operation.getActualSignature() != null && operation.getActualSignature().contains("identity<int>"))
				.findFirst()
				.orElseThrow(() -> new AssertionError("Expected explicit template instantiation"));

		assertEquals("identity<int>", instantiatedIdentity.getName());
		assertEquals("int", instantiatedIdentity.getReturnParameter().getType().toString());
		assertTrue(instantiatedIdentity.getTypeParameters().isEmpty());
	}
	
	@Test
	void processesCppPartialTemplateSpecializations() {
		String filePath = "src/templates.cpp";
		String fileContent = String.join("\n",
				"template <typename T>",
				"class Box {",
				"public:",
				"  T value(T input) {",
				"    return input;",
				"  }",
				"};",
				"template <typename T>",
				"class Box<T*> {",
				"public:",
				"  T* value(T* input) {",
				"    return input;",
				"  }",
				"};") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);

		UMLClass partialBox = model.getClassList().stream()
				.filter(umlClass -> umlClass.getName().contains("Box<T*>"))
				.findFirst()
				.orElseThrow(() -> new AssertionError("Expected partial specialized class"));
		assertTrue(partialBox.getActualSignature().contains("class Box<T*>"));
		assertEquals(List.of("T"), partialBox.getTypeParameterNames());
		assertEquals("T*", findOperation(partialBox.getOperations(), "value").getReturnParameter().getType().toString().replace(" ", ""));
	}

	@Test
	void preservesMacroArgumentLocationsDuringAstDiffProcessing() {
		String filePath = "src/assertions.cpp";
		String fileContent = String.join("\n",
				"#define ASSERT_EQ(lhs, rhs) if ((lhs) == (rhs)) {}",
				"void run() {",
				"  ASSERT_EQ(foo(), bar());",
				"}") + "\n";
		UMLModel model = new UMLModel(Set.of("src"));

		new CppFileProcessor(model).processCppFile(filePath, fileContent, true);

		UMLOperation run = findOperation(findClass(model.getClassList(), "assertions").getOperations(), "run");
		List<LocationInfo> invocationLocations = run.getAllOperationInvocations().stream()
				.map(AbstractCall::getLocationInfo)
				.toList();
		assertContainsLocation(invocationLocations, fileContent.indexOf("foo()"), "foo()".length());
		assertContainsLocation(invocationLocations, fileContent.indexOf("bar()"), "bar()".length());
	}

	@Test
	void excludesIncludedHeaderNodesFromSourceModel(@TempDir Path tempDir) throws IOException {
		Files.writeString(tempDir.resolve("fixture.h"), String.join("\n",
				"// HEADER_SENTINEL",
				"class HeaderOnly {",
				"public:",
				"  void hidden() {}",
				"};",
				"#define DECLARE_SOURCE_FUNCTION(name) void name() {}") + "\n");
		String fileContent = String.join("\n",
				"#include \"fixture.h\"",
				"// SOURCE_SENTINEL",
				"DECLARE_SOURCE_FUNCTION(sourceFunction)") + "\n";
		String filePath = tempDir.resolve("sample.cpp").toString();
		UMLModel model = new UMLModel(Set.of());

		new CppFileProcessor(model).processCppFile(filePath, fileContent, false);

		assertFalse(model.getClassList().stream()
				.anyMatch(umlClass -> umlClass.getName().equals("HeaderOnly") || umlClass.getName().endsWith(".HeaderOnly")));
		UMLClass moduleClass = findClass(model.getClassList(), "sample");
		assertNotNull(findOperation(moduleClass.getOperations(), "sourceFunction"));
		assertEquals(List.of(Directive.INCLUDE), moduleClass.getPreprocessorStatements().stream()
				.map(UMLPreprocessorStatement::getType)
				.toList());
		assertFalse(model.getCommentMap().values().stream()
				.flatMap(List::stream)
				.anyMatch(comment -> comment.getText().contains("HEADER_SENTINEL")));
		assertFalse(model.getClassList().stream()
				.flatMap(umlClass -> umlClass.getComments().stream())
				.anyMatch(comment -> comment.getText().contains("HEADER_SENTINEL")));
	}

	@Test
	void excludesIncludedHeaderNodesNestedInsideNamespace(@TempDir Path tempDir) throws IOException {
		Files.writeString(tempDir.resolve("nested.h"), String.join("\n",
				"class HeaderNested {",
				"public:",
				"  void hidden() {}",
				"};") + "\n");
		String fileContent = String.join("\n",
				"namespace Wrapper {",
				"#include \"nested.h\"",
				"void visible() {}",
				"}") + "\n";
		String filePath = tempDir.resolve("sample.cpp").toString();
		UMLModel model = new UMLModel(Set.of());

		new CppFileProcessor(model).processCppFile(filePath, fileContent, false);

		assertFalse(model.getClassList().stream()
				.anyMatch(umlClass -> umlClass.getName().equals("HeaderNested") ||
						umlClass.getName().endsWith(".HeaderNested")));
		assertNotNull(findOperation(findClass(model.getClassList(), "sample").getOperations(), "visible"));
	}

	@Test
	void preservesIncludedAccessLabelForFollowingSourceMember(@TempDir Path tempDir) throws IOException {
		Files.writeString(tempDir.resolve("public.inc"), "public:\n");
		String fileContent = String.join("\n",
				"class Container {",
				"private:",
				"#include \"public.inc\"",
				"void visible();",
				"};") + "\n";
		String filePath = tempDir.resolve("sample.cpp").toString();
		UMLModel model = new UMLModel(Set.of());

		new CppFileProcessor(model).processCppFile(filePath, fileContent, false);

		UMLOperation visible = findOperation(findClass(model.getClassList(), "Container").getOperations(), "visible");
		assertEquals(Visibility.PUBLIC, visible.getVisibility());
	}

	@Test
	void processesVariableOfQualifiedUnnamedStruct() {
		// the specifier of static const struct {...} is const struct, which made the unnamed struct and its variable disappear from the model
		String filePath = "kernel/signal.c";
		String fileContent = String.join("\n",
				"static const struct {",
				"  unsigned char limit, layout;",
				"} sig_sicodes[] = {",
				"  [SIGILL] = { NSIGILL, SIL_FAULT },",
				"};") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);

		UMLClass module = findClass(model.getClassList(), "signal");
		assertEquals(List.of("sig_sicodes"), module.getAttributes().stream().map(UMLAttribute::getName).toList());
		assertTrue(model.getClassList().stream().anyMatch(c -> c.getName().equals("signal.sig_sicodes")));
	}

	@Test
	void typesTemplateTypesWithWhatFollowsTheirTypeArguments() {
		// the pointer and reference operators and the nested names after the type arguments are part of the type
		String filePath = "containers.cpp";
		String fileContent = String.join("\n",
				"void f(const std::vector<int>& v, std::map<int, int>* m, std::vector<int>::iterator it, std::vector<int> w) {",
				"}",
				"void g(std::vector<std::vector<int> > a, const std::vector<int> & b) {",
				"}") + "\n";

		UMLOperation f = findOperation(findClass(processCppModel(filePath, fileContent).getClassList(), "containers").getOperations(), "f");

		assertEquals(List.of("const std.vector<int>&", "std.map<int, int>*", "std.vector<int>.iterator", "std.vector<int>"),
				f.getParameterTypeList().stream().map(UMLType::toString).toList());
		assertNotEquals(f.getParameterTypeList().get(0), f.getParameterTypeList().get(3));
		// the spaces before a closing tag or an operator are not part of the type
		UMLOperation g = findOperation(findClass(processCppModel(filePath, fileContent).getClassList(), "containers").getOperations(), "g");
		assertEquals(List.of("std.vector<std.vector<int>>", "const std.vector<int>&"), g.getParameterTypeList().stream().map(UMLType::toString).toList());
		assertEquals(f.getParameterTypeList().get(0), g.getParameterTypeList().get(1));
	}

	@Test
	void typesFunctionPointersByTheirSignature() {
		// a function pointer parameter or variable was typed by the return type of the function it points to, i.e., void for void (*init)(void)
		String filePath = "callbacks.cpp";
		String fileContent = String.join("\n",
				"struct handlers {",
				"  int (*compare)(const std::vector<int>&, long);",
				"};",
				"void once(once_t *state, void (*init)(void)) {",
				"  void (*log)(const char*, ...) = printf;",
				"}") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);

		// a function pointer member is an attribute typed like the function pointer variables
		UMLClass handlers = findClass(model.getClassList(), "callbacks.handlers");
		assertEquals(List.of(), handlers.getOperations());
		assertEquals("compare", handlers.getAttributes().get(0).getName());
		assertEquals("int (*)(const std.vector<int>&, long)", handlers.getAttributes().get(0).getType().toString());
		UMLOperation once = findOperation(findClass(model.getClassList(), "callbacks").getOperations(), "once");
		assertEquals(List.of("once_t*", "void (*)(void)"), once.getParameterTypeList().stream().map(UMLType::toString).toList());
		assertEquals("void (*)(const char*, ...)", once.getBody().getAllVariableDeclarations().get(0).getType().toString());
	}

	@Test
	void processesLoopMacroWithoutBracesAsCall() {
		// CDT parsed for_each_possible_cpu(cpu) followed by a statement as the declaration of cpu with the type for_each_possible_cpu
		String filePath = "kernel/fork.c";
		String fileContent = String.join("\n",
				"int nr_processes(void) {",
				"  int cpu;",
				"  int total = 0;",
				"  for_each_possible_cpu(cpu)",
				"    total += per_cpu(process_counts, cpu);",
				"  for_each_thread(leader, parent) {",
				"    total++;",
				"  }",
				"  return total;",
				"}") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);

		UMLOperation operation = findOperation(model.getClassList().get(0).getOperations(), "nr_processes");
		assertEquals(List.of("int cpu;", "int total = 0;", "for_each_possible_cpu(cpu)", "total += per_cpu(process_counts, cpu);", "for_each_thread(leader, parent)", "{", "return total;"),
				operation.getBody().getCompositeStatement().getStatements().stream().map(AbstractStatement::getString).map(String::strip).toList());
		assertEquals(CodeElementType.EXPRESSION_STATEMENT, operation.getBody().getCompositeStatement().getStatements().get(2).getLocationInfo().getCodeElementType());
		assertEquals(List.of("cpu", "total"), operation.getBody().getAllVariableDeclarations().stream().map(VariableDeclaration::getVariableName).toList());
	}

	@Test
	void processesQtClassMacros() {
		// Q_OBJECT, Q_PROPERTY and the access specifiers with signals and slots made CDT parse the members as problems
		String filePath = "src/catalog.h";
		String fileContent = String.join("\n",
				"#include <QObject>",
				"class Catalog : public QObject {",
				"  Q_OBJECT",
				"  Q_PROPERTY(int count READ count NOTIFY countChanged)",
				"public:",
				"  Q_INVOKABLE int count() const { return count_; }",
				"public slots:",
				"  void drop(int id) { count_--; emit countChanged(count_); }",
				"signals:",
				"  void countChanged(int count);",
				"private:",
				"  Q_DISABLE_COPY(Catalog)",
				"  int count_;",
				"};",
				"Q_DECLARE_METATYPE(Catalog*)") + "\n";

		UMLModel model = processCppModel(filePath, fileContent);

		UMLClass catalog = findClass(model.getClassList(), "Catalog");
		assertEquals(List.of("count", "drop", "countChanged"), catalog.getOperations().stream().map(UMLOperation::getName).toList());
		assertEquals(Visibility.PUBLIC, findOperation(catalog.getOperations(), "drop").getVisibility());
		assertEquals(Visibility.PUBLIC, findOperation(catalog.getOperations(), "countChanged").getVisibility());
		assertEquals(List.of("count_--;", "countChanged(count_);"), findOperation(catalog.getOperations(), "drop").getBody()
				.getCompositeStatement().getStatements().stream().map(AbstractCodeFragment::getString).map(String::strip).toList());
		assertEquals(Visibility.PRIVATE, findAttribute(catalog.getAttributes(), "count_").getVisibility());
	}

	@Test
	void pairsDirectivesWithEqualValuesOnlyWhenTheyHaveTheSameType() {
		UMLClass before = findClass(processCppModel("src/sample.c", String.join("\n",
				"#define KEEP 1",
				"#if 0",
				"int unused;",
				"#endif",
				"#define OLD_LIMIT 8") + "\n").getClassList(), "sample");
		UMLClass after = findClass(processCppModel("src/sample.c", String.join("\n",
				"#define KEEP 1",
				"#define PLATFORM_IS_WASM 0",
				"#define NEW_LIMIT 8") + "\n").getClassList(), "sample");

		UMLPreprocessorStatementListDiff diff = new UMLPreprocessorStatementListDiff(before.getPreprocessorStatements(), after.getPreprocessorStatements());

		assertEquals(List.of("#define OLD_LIMIT 8 -> #define NEW_LIMIT 8"), diff.getChangedStatements().stream()
				.map(pair -> pair.getLeft() + " -> " + pair.getRight())
				.toList());
	}

	@Test
	void modelsDirectivesOfInactiveBranchesOnceWithTheirWholeValue() {
		UMLClass before = findClass(processCppModel("src/sample.c", inactiveMacro("while (row < last_row)")).getClassList(), "sample");
		UMLClass after = findClass(processCppModel("src/sample.c", inactiveMacro("for (row = 1; row < height; ++row)")).getClassList(), "sample");

		assertEquals(List.of(Directive.IF, Directive.INCLUDE, Directive.DEFINE, Directive.UNDEF, Directive.ENDIF), before.getPreprocessorStatements().stream()
				.map(UMLPreprocessorStatement::getType)
				.toList());
		UMLPreprocessorStatementListDiff diff = new UMLPreprocessorStatementListDiff(before.getPreprocessorStatements(), after.getPreprocessorStatements());
		assertEquals(List.of("FILTER_LINE"), diff.getChangedStatements().stream()
				.map(pair -> pair.getLeft().getName().get())
				.toList());
		assertTrue(diff.getCommonStatements().stream().noneMatch(pair -> pair.getLeft().getType() == Directive.DEFINE));
	}

	private static String inactiveMacro(String loop) {
		return String.join("\n",
				"#if defined(USE_DSP)",
				"#include <assert.h>",
				"#define FILTER_LINE(PREDS) do { \\",
				"    " + loop + " { \\",
				"      filter(PREDS); \\",
				"    } \\",
				"  } while (0)",
				"#undef FILTER_LINE",
				"#endif") + "\n";
	}

	private static void assertContainsLocation(List<LocationInfo> locations, int startOffset, int length) {
		assertTrue(locations.stream().anyMatch(location ->
				location.getStartOffset() == startOffset && location.getLength() == length),
				() -> "Expected location [" + startOffset + ", " + (startOffset + length) + ") but found " +
						locations.stream()
								.map(location -> "[" + location.getStartOffset() + ", " + location.getEndOffset() + ")")
								.toList());
	}

	private static UMLOperation findOperation(List<UMLOperation> operations, String name) {
		return operations.stream()
				.filter(operation -> operation.getName().equals(name))
				.findFirst()
				.orElseThrow(() -> new AssertionError("Expected operation: " + name));
	}

	@Test
	void namesCallsOfStringLiterals() {
		// Issue #1219: linux asm operands and macros expanding to string literals are calls of a string literal in CDT
		String filePath = "include/asm-x86/processor.c";
		String fileContent = String.join("\n",
				"#define IPW2100_FW_PREFIX \"ipw2100-\" __stringify(1) \".\" __stringify(3)",
				"#define IPW2100_FW_NAME(x) IPW2100_FW_PREFIX \"\" x \".fw\"",
				"static inline void prefetch(const void *x)",
				"{",
				"\talternative_input(\"prefetcht0 (%1)\", \"prefetchnta (%1)\", X86_FEATURE_XMM, \"r\" (x));",
				"}",
				"static int load_firmware(int mode)",
				"{",
				"\tchar *fw_name;",
				"\tfw_name = IPW2100_FW_NAME(\"-i\");",
				"\treturn 0;",
				"}") + "\n";

		UMLClass moduleClass = findClass(processCppModel(filePath, fileContent).getClassList(), "processor");
		List<String> prefetchCalls = findOperation(moduleClass.getOperations(), "prefetch").getAllOperationInvocations().stream().map(AbstractCall::getName).toList();
		assertTrue(prefetchCalls.contains("\"r\""), prefetchCalls.toString());
		List<String> loadFirmwareCalls = findOperation(moduleClass.getOperations(), "load_firmware").getAllOperationInvocations().stream().map(AbstractCall::getName).toList();
		assertTrue(loadFirmwareCalls.contains("IPW2100_FW_NAME(\"-i\")"), loadFirmwareCalls.toString());
	}

	@Test
	void parsesStringifiedMacroArgumentsAsStringLiterals() {
		// Issue #1219: with the linux stub, __stringify gives a string literal, so the firmware name is one assignment without calls
		String filePath = "drivers/net/wireless/ipw2100.c";
		String fileContent = String.join("\n",
				"#include <linux/kernel.h>",
				"#define IPW2100_FW_PREFIX \"ipw2100-\" __stringify(1) \".\" __stringify(3)",
				"#define IPW2100_FW_NAME(x) IPW2100_FW_PREFIX \"\" x \".fw\"",
				"static int load_firmware(int mode)",
				"{",
				"\tchar *fw_name;",
				"\tfw_name = IPW2100_FW_NAME(\"-i\");",
				"\treturn 0;",
				"}") + "\n";

		UMLOperation loadFirmware = findOperation(findClass(processCppModel(filePath, fileContent).getClassList(), "ipw2100").getOperations(), "load_firmware");
		assertEquals(List.of("char *fw_name;", "fw_name = IPW2100_FW_NAME(\"-i\");", "return 0;"),
				loadFirmware.getBody().getCompositeStatement().getLeaves().stream().map(leaf -> leaf.getString().trim()).toList());
		assertTrue(loadFirmware.getAllOperationInvocations().isEmpty());
	}

	@Test
	void keepsBodiesOfFunctionsWithAnnotationsBeforeTheBody() {
		// Issue #1273: the context analysis annotations of the Linux kernel between the parameters and the body, i.e., __context_unsafe() in
		// void raw_spin_rq_lock_nested(struct rq *rq, int subclass) __context_unsafe() {...} of kernel/sched/core.c, which no stub defines
		List<String> annotations = List.of("__context_unsafe()", "__context_unsafe(/* acquires multiple */)", "__no_context_analysis", "__must_not_hold(&rq->lock)",
				"__acquires(rq->lock)", "__context_unsafe(/* acquires multiple */)\n\t__acquires(&runqueues.__lock) /* overapproximation */");
		for(String include : List.of("", "#include <linux/spinlock.h>\n")) {
			for(String annotation : annotations) {
				String fileContent = include + "struct rq { int lock; };\n\nvoid lock_rq(struct rq *rq, int subclass)\n\t" + annotation + "\n{\n\tint x = subclass;\n\trq->lock = x;\n}\n\nint other(int a)\n{\n\treturn a + 1;\n}\n";
				UMLOperation lockRq = findOperation(findClass(processCppModel("kernel/sched/f.c", fileContent).getClassList(), "f").getOperations(), "lock_rq");
				assertNotNull(lockRq.getBody(), include + annotation);
				assertEquals(List.of("int x = subclass;", "rq->lock = x;"), lockRq.getBody().getCompositeStatement().getLeaves().stream().map(leaf -> leaf.getString().trim()).toList(), include + annotation);
			}
		}
		// the lock annotations of the stub take several locks, i.e., __releases(__rq_lockp(rq), &p->pi_lock) of affine_move_task
		String fileContent = "#include <linux/spinlock.h>\nstatic int affine_move_task(struct rq *rq, struct task_struct *p)\n\t__releases(__rq_lockp(rq), &p->pi_lock)\n{\n\treturn 0;\n}\n";
		assertNotNull(findOperation(findClass(processCppModel("kernel/sched/core.c", fileContent).getClassList(), "core").getOperations(), "affine_move_task").getBody());
	}

	@Test
	void keepsCppFunctionVariantsOfNestedConditionalGroups() {
		// Issue #1218: linux kernel/fork.c defines alloc_thread_stack_node in three branches of nested conditional groups
		String filePath = "kernel/fork.c";
		String fileContent = String.join("\n",
				"#ifdef CONFIG_VMAP_STACK",
				"static int alloc_thread_stack_node(int node)",
				"{",
				"\treturn 1;",
				"}",
				"#else /* !CONFIG_VMAP_STACK */",
				"#if THREAD_SIZE >= PAGE_SIZE",
				"static int alloc_thread_stack_node(int node)",
				"{",
				"\treturn 2;",
				"}",
				"#else /* !(THREAD_SIZE >= PAGE_SIZE) */",
				"static int alloc_thread_stack_node(int node)",
				"{",
				"\treturn 3;",
				"}",
				"#endif",
				"#endif /* CONFIG_VMAP_STACK */") + "\n";

		List<UMLOperation> variants = siblingVariants(findClass(processCppModel(filePath, fileContent).getClassList(), "fork").getOperations(), "alloc_thread_stack_node", 3);
		assertEquals(List.of(2, 8, 13), variants.stream().map(operation -> operation.getLocationInfo().getStartLine()).toList());
		assertEquals("#ifdef CONFIG_VMAP_STACK[0]", variants.get(0).getPreprocessorBranch());
		assertEquals("#ifdef CONFIG_VMAP_STACK[1] > #if THREAD_SIZE >= PAGE_SIZE[0]", variants.get(1).getPreprocessorBranch());
		assertEquals("#ifdef CONFIG_VMAP_STACK[1] > #if THREAD_SIZE >= PAGE_SIZE[1]", variants.get(2).getPreprocessorBranch());
	}

	@Test
	void mapsCppFunctionVariantsToTheVariantOfTheSameBranch() throws Exception {
		String filePath = "kernel/fork.c";
		String before = String.join("\n",
				"#ifdef CONFIG_VMAP_STACK",
				"static int alloc_thread_stack_node(int node)",
				"{",
				"\treturn allocate(node);",
				"}",
				"#else",
				"static int alloc_thread_stack_node(int node)",
				"{",
				"\treturn 0;",
				"}",
				"#endif") + "\n";
		String after = String.join("\n",
				"#ifdef CONFIG_VMAP_STACK",
				"static int alloc_thread_stack_node(int node)",
				"{",
				"\treturn allocate(node + 1);",
				"}",
				"#else",
				"static int alloc_thread_stack_node(int node)",
				"{",
				"\treturn 0;",
				"}",
				"#endif") + "\n";

		UMLModelDiff diff = processCppModel(filePath, before).diff(processCppModel(filePath, after));

		assertTrue(diff.getRefactorings().isEmpty());
		UMLClassBaseDiff classDiff = diff.getUMLClassDiff("fork");
		assertTrue(classDiff.getRemovedOperations().isEmpty());
		assertTrue(classDiff.getAddedOperations().isEmpty());
		List<UMLOperationBodyMapper> mappers = classDiff.getOperationBodyMapperList();
		assertEquals(2, mappers.size());
		for(UMLOperationBodyMapper mapper : mappers) {
			assertEquals(mapper.getOperation1().getPreprocessorBranch(), mapper.getOperation2().getPreprocessorBranch());
			assertEquals(mapper.getOperation1().getLocationInfo().getStartLine(), mapper.getOperation2().getLocationInfo().getStartLine());
		}
	}

	@Test
	void endsCppProblemFunctionDefinitionWithItsBodyAcrossConditionalDirectives() {
		// linux kernel/fork.c: CDT splits the definition of an unknown macro at the #ifdef in its body,
		// with a macro of several arguments, since an unknown macro whose argument is a name, i.e., SYSCALL_DEFINE0(fork), is defined as the head of the function
		String filePath = "kernel/fork.c";
		String fileContent = String.join("\n",
				"SYSCALL_DEFINE1(fork, unsigned long, flags)",
				"{",
				"#ifdef CONFIG_MMU",
				"\treturn kernel_clone(&args);",
				"#else",
				"\treturn -EINVAL;",
				"#endif",
				"}") + "\n";

		List<UMLProblemDeclaration> problems = findClass(processCppModel(filePath, fileContent).getClassList(), "fork").getProblemDeclarations();

		assertEquals(1, problems.size());
		assertEquals(0, problems.get(0).getLocationInfo().getStartOffset());
		assertEquals(fileContent.lastIndexOf('}') + 1, problems.get(0).getLocationInfo().getEndOffset());
	}

	@Test
	void endsCppProblemInitializerWithItsSemicolonAcrossConditionalDirectives() {
		// linux mm/mmap.c: CDT splits a declaration with an initializer list at the #ifdef in it
		String filePath = "mm/mmap.c";
		String fileContent = String.join("\n",
				"static const struct ctl_table mmap_table[] = {",
				"\t{",
				"\t\t.procname = \"max_map_count\",",
				"\t},",
				"#ifdef CONFIG_HAVE_ARCH_MMAP_RND_BITS",
				"\t{",
				"\t\t.procname = \"mmap_rnd_bits\",",
				"\t},",
				"#endif",
				"};") + "\n";

		List<UMLProblemDeclaration> problems = findClass(processCppModel(filePath, fileContent).getClassList(), "mmap").getProblemDeclarations();

		assertTrue(problems.size() <= 1);
		for(UMLProblemDeclaration problem : problems) {
			assertEquals(0, problem.getLocationInfo().getStartOffset());
			assertEquals(fileContent.lastIndexOf(';') + 1, problem.getLocationInfo().getEndOffset());
		}
	}

	@Test
	void parsesKnRFunctionDefinitionsWithTheirParameterDeclarations() {
		// gwsw/less command.c and madler/zlib deflate.c before their conversions to C89: the C++ parser cannot parse the declaration lists
		String filePath = "command.c";
		String fileContent = String.join("\n",
				"static int old_style(a, b, n)",
				"\tint a;",
				"\tchar *b; /* buffer */",
				"{",
				"\tint c = a + n;",
				"\treturn b[c];",
				"}",
				"#ifdef FASTEST",
				"static int fastest(s)",
				"\tdeflate_state *s;",
				"{",
				"\treturn s->level;",
				"}",
				"#endif",
				"static int implicit(c)",
				"{",
				"\treturn c;",
				"}",
				"#define voidpf",
				"void zcfree(voidpf opaque, voidpf ptr) {",
				"\treturn;",
				"}") + "\n";

		UMLClass module = findClass(processCppModel(filePath, fileContent).getClassList(), "command");
		UMLOperation oldStyle = module.getOperations().stream().filter(operation -> operation.getName().equals("old_style")).findFirst().orElseThrow();
		assertEquals(List.of("a", "b", "n"), oldStyle.getParameterNameList());
		assertEquals(List.of("int", "char*", "int"), oldStyle.getParameterTypeList().stream().map(UMLType::toString).toList());
		VariableDeclaration b = oldStyle.getParameterDeclarationList().get(1);
		assertEquals(fileContent.indexOf("char *b;"), b.getLocationInfo().getStartOffset());
		assertTrue(bodyContains(oldStyle, "return b[c];"));
		assertTrue(oldStyle.getBody().getAllVariableDeclarations().stream().anyMatch(variable -> variable.getVariableName().equals("c")));

		UMLOperation fastest = module.getOperations().stream().filter(operation -> operation.getName().equals("fastest")).findFirst().orElseThrow();
		assertEquals(List.of("deflate_state*"), fastest.getParameterTypeList().stream().map(UMLType::toString).toList());
		assertTrue(bodyContains(fastest, "return s->level;"));

		UMLOperation implicit = module.getOperations().stream().filter(operation -> operation.getName().equals("implicit")).findFirst().orElseThrow();
		assertEquals(List.of("c"), implicit.getParameterNameList());
		assertEquals(List.of("int"), implicit.getParameterTypeList().stream().map(UMLType::toString).toList());

		//not K&R: the types of the parameters, written before the names, are macros defined as empty, i.e., voidpf of zlib's zcfree once the preamble defines it
		UMLOperation zcfree = module.getOperations().stream().filter(operation -> operation.getName().equals("zcfree")).findFirst().orElseThrow();
		assertFalse(zcfree.getParameterNameList().contains("opaque"));
	}

	//the variants of a function defined in sibling branches of conditional groups, each with its own branch identity
	private static List<UMLOperation> siblingVariants(List<UMLOperation> operations, String name, int count) {
		List<UMLOperation> variants = operations.stream().filter(operation -> operation.getName().equals(name)).toList();
		assertEquals(count, variants.size());
		assertEquals(count, variants.stream().map(UMLOperation::getPreprocessorBranch).filter(Objects::nonNull).distinct().count());
		return variants;
	}

	private static boolean bodyContains(UMLOperation operation, String text) {
		return operation.getBody().getCompositeStatement().getLeaves().stream().anyMatch(leaf -> leaf.getString().contains(text));
	}

	//the variants of a class in sibling preprocessor branches, in their order in the file, each identified by its branch
	private static List<UMLClass> classVariants(List<UMLClass> classes, String name, int count) {
		List<UMLClass> variants = classes.stream()
				.filter(umlClass -> umlClass.getName().equals(name) || umlClass.getName().endsWith("." + name))
				.sorted(Comparator.comparingInt(umlClass -> umlClass.getLocationInfo().getStartOffset()))
				.toList();
		assertEquals(count, variants.size(), classes.stream().map(UMLClass::getName).toList().toString());
		assertEquals(count, variants.stream().map(UMLClass::getPreprocessorBranch).filter(Objects::nonNull).distinct().count());
		return variants;
	}

	private static UMLClass findClass(List<UMLClass> classes, String name) {
		return classes.stream()
				.filter(umlClass -> umlClass.getName().equals(name) || umlClass.getName().endsWith("." + name))
				.findFirst()
				.orElseThrow(() -> new AssertionError("Expected class: " + name));
	}

	private static UMLTypeAlias findTypeAlias(UMLClass umlClass, String name) {
		return umlClass.getTypeAliasList().stream()
				.filter(typeAlias -> typeAlias.getNonQualifiedName().equals(name))
				.findFirst()
				.orElseThrow(() -> new AssertionError("Expected type alias: " + name));
	}

	//issue #1249: u64 is the type of static u64 a(int x), so the unknown name in u64 __weak d(void) is __weak, not u64,
	//whose empty definition left a without a type and dropped it from the model
	@Test
	void keepsFunctionsReturningTypeUsedBeforeUnknownAttribute() {
		String fileContent = String.join("\n",
				"#include \"sched.h\"",
				"",
				"static u64 a(int x)",
				"{",
				"\treturn x;",
				"}",
				"",
				"void b(void)",
				"{",
				"}",
				"",
				"u64 __weak d(void)",
				"{",
				"\treturn 0;",
				"}") + "\n";

		UMLModel model = processCppModel("src/x.c", fileContent);

		assertEquals(1, model.getClassList().size());
		assertEquals(List.of("a", "b", "d"), model.getClassList().get(0).getOperations().stream().map(UMLOperation::getName).toList());
	}

	//issue #1249 regression: CDT reads the constructor CV_WRAP Dictionary(); as a function of type CV_WRAP, which is still a macro,
	//so in CV_WRAP Mat getMarkerBits(...) Mat was defined as empty and the class was lost (opencv aruco_dictionary.hpp)
	@Test
	void keepsClassWithConstructorAfterUnknownMacro() {
		String fileContent = String.join("\n",
				"namespace cv {",
				"class CV_EXPORTS_W_SIMPLE Dictionary {",
				"public:",
				"    CV_PROP_RW Mat bytesList;",
				"    CV_WRAP Dictionary();",
				"    CV_WRAP Mat getMarkerBits(int markerId) const;",
				"};",
				"CV_EXPORTS Dictionary getPredefinedDictionary(int name);",
				"}") + "\n";

		UMLModel model = processCppModel("src/dictionary.hpp", fileContent);

		UMLClass dictionary = model.getClassList().stream().filter(c -> c.getNonQualifiedName().equals("Dictionary")).findFirst().orElseThrow();
		assertEquals(List.of("Dictionary", "getMarkerBits"), dictionary.getOperations().stream().map(UMLOperation::getName).toList());
		assertEquals(List.of("bytesList"), dictionary.getAttributes().stream().map(UMLAttribute::getName).toList());
		assertEquals("Mat", dictionary.getAttributes().get(0).getType().toString());
	}

	private static UMLAttribute findAttribute(List<UMLAttribute> attributes, String name) {
		return attributes.stream()
				.filter(attribute -> attribute.getName().equals(name))
				.findFirst()
				.orElseThrow(() -> new AssertionError("Expected attribute: " + name));
	}

	private static UMLImport findImport(UMLClass umlClass, String name) {
		return umlClass.getImportedTypes().stream()
				.filter(umlImport -> umlImport.getName().equals(name))
				.findFirst()
				.orElseThrow(() -> new AssertionError("Expected import: " + name));
	}

	private static List<String> parameterTypeNames(UMLOperation operation) {
		return operation.getParameterTypeList().stream()
				.map(Object::toString)
				.toList();
	}

	private static void assertVariableInScope(UMLOperation operation, String statementText, String variableName) {
		AbstractCodeFragment statement = operation.getBody().getCompositeStatement().getLeaves().stream()
				.filter(leaf -> leaf.getString().contains(statementText))
				.findFirst()
				.orElseThrow(() -> new AssertionError("Expected statement: " + statementText));
		assertTrue(operation.getVariableDeclarationsInScope(statement.getLocationInfo()).stream()
				.anyMatch(variableDeclaration -> variableDeclaration.getVariableName().equals(variableName)));
	}

	private static final String FIELD_VARIANTS = String.join("\n",
			"struct S {",
			"#ifdef X",
			"  int size;",
			"#else",
			"  long size;",
			"#endif",
			"  int count;",
			"};",
			"int total(struct S *s) { return s->size + s->count; }") + "\n";

	private static List<String> refactorings(String before, String after) throws Exception {
		String filePath = "src/variants.c";
		return processCppModel(filePath, before).diff(processCppModel(filePath, after)).getRefactorings().stream().map(Object::toString).toList();
	}

	//each variant of a field is paired with the variant of its branch, i.e., int size of #ifdef X with int size, not with long size of #else
	@Test
	void pairsCppFieldVariantsByTheirBranch() throws Exception {
		assertEquals(List.of("Change Attribute Type\tsize : int to size : short in class variants.S"),
				refactorings(FIELD_VARIANTS, FIELD_VARIANTS.replace("  int size;", "  short size;")));
		assertEquals(List.of("Change Attribute Type\tsize : long to size : long long in class variants.S"),
				refactorings(FIELD_VARIANTS, FIELD_VARIANTS.replace("  long size;", "  long long size;")));
	}

	//the references renamed once rename every variant of the field
	@Test
	void renamesEveryCppFieldVariant() throws Exception {
		String after = FIELD_VARIANTS.replace("  int size;", "  int length;").replace("  long size;", "  long length;").replace("s->size", "s->length");
		assertEquals(List.of("Rename Attribute\tsize : int to length : int in class variants.S", "Rename Attribute\tsize : long to length : long in class variants.S"),
				refactorings(FIELD_VARIANTS, after).stream().sorted().toList());
	}

	//a variant whose sibling is renamed is no longer a variant, but its enclosing branch still pairs it with the variant of the same branch,
	//i.e., long size of #else with long size, and not int size of #ifdef X, renamed without references
	@Test
	void pairsCppVariantsWhoseSiblingIsRenamedByTheirBranch() throws Exception {
		assertEquals(List.of(), refactorings(FIELD_VARIANTS, FIELD_VARIANTS.replace("  int size;", "  int length;")));
		String functions = String.join("\n",
				"#ifdef X",
				"int f(int a)",
				"{",
				"  int r = a * 2;",
				"  return r;",
				"}",
				"#else",
				"int f(int a)",
				"{",
				"  long q = a + 7;",
				"  return (int) q;",
				"}",
				"#endif") + "\n";
		assertEquals(List.of("Rename Method\tpublic f(a int) : int renamed to public h(a int) : int in class variants"),
				refactorings(functions, functions.replaceFirst("int f\\(int a\\)", "int h(int a)")));
	}

	private static UMLModel processCppModel(String filePath, String fileContent) {
		UMLModel model = new UMLModel(Set.of("src"));
		CppFileProcessor processor = new CppFileProcessor(model);
		processor.processCppFile(filePath, fileContent, false);
		return model;
	}
}
