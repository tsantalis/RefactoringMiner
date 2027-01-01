package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringHandler;
import org.refactoringminer.api.RefactoringType;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

//a part of a statement is replaced with the call of an extracted method, which returns this part with changes
public class TestExtractMethodFromPartOfStatement {

	//the awaited call is the value of the function before and after the change (tokio c637f6e7)
	@Test
	public void testAwaitedCall() {
		assertExtracted("rename.rs", """
				pub async fn rename(from: PathBuf, to: PathBuf) -> io::Result<()> {
				    asyncify(move || std::fs::rename(from, to)).await
				}
				""", """
				pub async fn rename(from: PathBuf, to: PathBuf) -> io::Result<()> {
				    rename_blocking(from, to).await
				}
				async fn rename_blocking(from: PathBuf, to: PathBuf) -> io::Result<()> {
				    asyncify(move || std::fs::rename(from, to)).await
				}
				""", "rename_blocking");
	}

	//min is statically imported from Math, and the offset is passed as the default value (commons-io c070fefb)
	@Test
	public void testCallWithStaticImport() {
		assertExtracted("Stream.java", """
				class Stream {
					int offset;
					Stream(byte[] data, int offset) {
						this.offset = min(offset, data.length > 0 ? data.length : offset);
					}
				}
				""", """
				class Stream {
					int offset;
					Stream(byte[] data, int offset) {
						this.offset = minPosLen(data, offset);
					}
					private static int minPosLen(byte[] data, int defaultValue) {
						return Math.min(defaultValue, data.length > 0 ? data.length : defaultValue);
					}
				}
				""", "minPosLen");
	}

	//the error has a different help message in the extracted function (nushell 4089cf96)
	@Test
	public void testStructWithChangedMessage() {
		assertExtracted("string.rs", """
				fn action(input: &Value, span: Span) -> Value {
				    Value::error(ShellError::CantConvert { to_type: "string".into(), span, help: Some("try using the decode command".into()) }, span)
				}
				""", """
				fn action(input: &Value, span: Span) -> Value {
				    Value::error(binary_input_error(span), span)
				}
				fn binary_input_error(span: Span) -> ShellError {
				    ShellError::CantConvert { to_type: "string".into(), span, help: Some("does not decode bytes".into()) }
				}
				""", "binary_input_error");
	}

	//the elements of the generator are formatted in the calling method, and returned as a list from the extracted one (scrapy 3f129418)
	@Test
	public void testGeneratorReturnedAsList() {
		assertExtracted("genspider.py", """
				class Command:
				    def list_templates(self):
				        print("\\n".join(f"  {file.stem}" for file in sorted(self.dir) if file.suffix == ".tmpl"))
				""", """
				class Command:
				    def list_templates(self):
				        print("\\n".join(f"  {name}" for name in self.template_names()))

				    def template_names(self):
				        return [file.stem for file in sorted(self.dir) if file.suffix == ".tmpl"]
				""", "template_names");
	}

	//the new method calls the method with the same name on another object
	@Test
	public void testCallOfAnotherObject() {
		assertNothingExtracted("Service.java", """
				class Service {
					void report(String id, Date date) {
						log(Level.INFO, sessions.find(id, 10), date);
					}
				}
				""", """
				class Service {
					void report(String id, Date date) {
						log(Level.INFO, owner(date), date);
					}
					private User owner(Date created) {
						return users.find(created, true);
					}
				}
				""");
	}

	private static void assertExtracted(String file, String before, String after, String methodName) {
		List<String> extracted = extractedMethods(file, before, after);
		assertEquals(1, extracted.size(), extracted.toString());
		assertEquals(true, extracted.get(0).contains(" " + methodName + "("), extracted.toString());
	}

	private static void assertNothingExtracted(String file, String before, String after) {
		assertEquals(List.of(), extractedMethods(file, before, after));
	}

	private static List<String> extractedMethods(String file, String before, String after) {
		List<String> extracted = new ArrayList<>();
		new GitHistoryRefactoringMinerImpl().detectAtFileContents(Map.of(file, before), Map.of(file, after), new RefactoringHandler() {
			@Override
			public void handle(String commitId, List<Refactoring> refactorings) {
				for(Refactoring refactoring : refactorings) {
					if(refactoring.getRefactoringType().equals(RefactoringType.EXTRACT_OPERATION)) {
						extracted.add(refactoring.toString());
					}
				}
			}
		});
		return extracted;
	}
}
