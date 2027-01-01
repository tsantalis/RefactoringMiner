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

import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.diff.ExtractOperationRefactoring;

//the call of an extracted method is found, when the types of its arguments are inferred from the variables in scope, and converted to the types of the parameters
public class TestExtractMethodWithInferredArgumentTypes {

	//the argument this.type is the field Optional<Type>, and not the parameter type of the constructor (kafka a0d918c5)
	@Test
	public void testFieldWithTheNameOfAParameter() {
		assertExtracted("Spec.java", """
				class Spec {
					private final Optional<Type> type;
					Spec(String type, int size) {
						this.type = Optional.ofNullable(Type.of(type));
						if(this.type.isPresent() && size < 0) {
							throw new IllegalArgumentException("negative size");
						}
						register(size);
					}
				}
				""", """
				class Spec {
					private final Optional<Type> type;
					Spec(String type, int size) {
						this.type = Optional.ofNullable(Type.of(type));
						validate(this.type, size);
						register(size);
					}
					private static void validate(Optional<Type> type, int size) {
						if(type.isPresent() && size < 0) {
							throw new IllegalArgumentException("negative size");
						}
					}
				}
				""", "validate");
	}

	//Equals is not declared in the model, but there is only one method reportMatcher with one parameter (mockito d7436bd5)
	@Test
	public void testArgumentWithTypeNotInTheModel() {
		assertExtracted("Matchers.java", """
				class Matchers {
					static Object eq(Object value) {
						LastArguments.instance().reportMatcher(new Equals(value));
						return null;
					}
				}
				""", """
				class Matchers {
					static Object eq(Object value) {
						reportMatcher(new Equals(value));
						return null;
					}
					private static void reportMatcher(Matcher<?> matcher) {
						LastArguments.instance().reportMatcher(matcher);
					}
				}
				""", "reportMatcher");
	}

	//the receiver of the call is the argument of the first parameter of the extension method, and perMember.Concat(perMap) is not a string (AutoMapper 402651e7)
	@Test
	public void testExtensionMethod() {
		assertExtracted("ExpressionBuilder.cs", """
				public static class ExpressionBuilder {
					public static Expression Apply(this MemberMap memberMap, Expression source, IEnumerable<Transformer> perMember, IEnumerable<Transformer> perMap) {
						var result = source;
						foreach (var transformer in perMember.Concat(perMap)) {
							if (transformer.IsMatch(memberMap)) {
								result = ToType(transformer.Replace(result), memberMap.DestinationType);
							}
						}
						return result;
					}
				}
				""", """
				public static class ExpressionBuilder {
					public static Expression Apply(this MemberMap memberMap, Expression source, IEnumerable<Transformer> perMember, IEnumerable<Transformer> perMap) {
						return memberMap.ApplyAll(source, perMember.Concat(perMap));
					}
					private static Expression ApplyAll(this MemberMap memberMap, Expression result, IEnumerable<Transformer> transformers) {
						foreach (var transformer in transformers) {
							if (transformer.IsMatch(memberMap)) {
								result = ToType(transformer.Replace(result), memberMap.DestinationType);
							}
						}
						return result;
					}
				}
				""", "ApplyAll");
	}

	//string is passed to string | null
	@Test
	public void testUnionType() {
		assertExtracted("config.ts", """
				export class Config {
					load(name: string, retries: number): void {
						const path = this.resolve(name);
						if (path === undefined) {
							this.logger.warn('missing ' + name);
						}
						this.retries = retries;
					}
				}
				""", """
				export class Config {
					load(name: string, retries: number): void {
						this.check(name);
						this.retries = retries;
					}
					private check(name: string | null): void {
						const path = this.resolve(name);
						if (path === undefined) {
							this.logger.warn('missing ' + name);
						}
					}
				}
				""", "check");
	}

	//the variable from shadows the parameter from (tokio c637f6e7)
	@Test
	public void testShadowedParameter() {
		assertExtracted("rename.rs", """
				pub fn rename(from: impl AsRef<Path>, attempts: usize) -> io::Result<()> {
				    let from: PathBuf = from.as_ref().to_owned();
				    let metadata = std::fs::metadata(&from)?;
				    if metadata.is_dir() {
				        return Err(unsupported(attempts));
				    }
				    log(attempts);
				    Ok(())
				}
				""", """
				pub fn rename(from: impl AsRef<Path>, attempts: usize) -> io::Result<()> {
				    let from: PathBuf = from.as_ref().to_owned();
				    check(from, attempts)?;
				    log(attempts);
				    Ok(())
				}

				fn check(from: PathBuf, attempts: usize) -> io::Result<()> {
				    let metadata = std::fs::metadata(&from)?;
				    if metadata.is_dir() {
				        return Err(unsupported(attempts));
				    }
				    Ok(())
				}
				""", "check");
	}

	//unsigned int is converted to int (notepad-plus-plus 5c181318)
	@Test
	public void testNumericConversion() {
		assertExtracted("convert.cpp", """
				void convert(unsigned int value, char *buffer) {
					if (value > LIMIT) {
						reportOverflow(value);
						resetState();
					}
					buffer[0] = encode(value);
				}
				""", """
				void convert(unsigned int value, char *buffer) {
					checkLimit(value);
					buffer[0] = encode(value);
				}
				void checkLimit(int value) {
					if (value > LIMIT) {
						reportOverflow(value);
						resetState();
					}
				}
				""", "checkLimit");
	}

	//the overload is decided by the types of the arguments
	@Test
	public void testOverloadedMethod() {
		String before = """
				class Printer {
					void print(String text, int width) {
						out.append(pad(text));
						out.append(separator);
						flush(width);
					}
				}
				""";
		String after = """
				class Printer {
					void print(String text, int width) {
						write(text);
						flush(width);
					}
					private void write(String value) {
						out.append(pad(value));
						out.append(separator);
					}
					private void write(Integer value) {
						out.append(pad(value));
						out.append(separator);
					}
				}
				""";
		List<String> extracted = extractedMethods("Printer.java", before, after);
		assertEquals(1, extracted.size(), extracted.toString());
		assertEquals(true, extracted.get(0).contains("write(value String)"), extracted.toString());
	}

	//the only mapped statement is a call replaced with a call having no name in common with it (EditorXR 29eff1b5)
	@Test
	public void testUnrelatedCall() {
		assertNotExtracted("SpatialHash.cs", """
				class SpatialHash {
					public void RemoveObject(SpatialObject obj) {
						m_SpatialObjects.Remove(obj);
						List<Vector4i> removeBuckets = obj.GetRemoveBuckets();
						obj.ClearBuckets();
					}
				}
				""", """
				class SpatialHash {
					public void RemoveObject(SpatialObject obj) {
						List<Vector4i> removeBuckets = obj.GetRemoveBuckets();
						obj.ClearBuckets();
						RemoveObjectFromBuckets(removeBuckets, obj);
					}
					internal void RemoveObjectFromBuckets(ICollection<Vector4i> buckets, SpatialObject spatialObject) {
						foreach (var bucket in buckets) {
							RemoveObjectFromBucket(bucket, spatialObject);
						}
					}
				}
				""");
	}

	//the initializer of a loop, and a returned constant are no evidence of extracted code (opencv eca8ab30)
	@Test
	public void testLoopInitializerAndReturnedConstant() {
		assertNotExtracted("svd.cpp", """
				void svd(const float* a, const float* b, int m) {
					int k;
					double p = 0;
					for( k = 0; k < m; k++ )
						p += (double)a[k]*b[k];
					for( k = 0; k < m; k++ )
						rotate(a[k], b[k], p);
				}
				""", """
				void svd(const float* a, const float* b, int m) {
					int k;
					double p = 0;
					k = dotD(a, b, m, &p);
					for( ; k < m; k++ )
						p += (double)a[k]*b[k];
					for( k = 0; k < m; k++ )
						rotate(a[k], b[k], p);
				}
				int dotD(const float* x, const float* y, int n, double* result) {
					if( n < 2*lanes() )
						return 0;
					int k = 0;
					v_float64 s0 = vx_setzero();
					v_float64 s1 = vx_setzero();
					int step = lanes();
					while( k <= n - step ) {
						v_float32 t0 = vx_load(x + k);
						v_float32 t1 = vx_load(y + k);
						s0 = v_fma(t0, t1, s0);
						s1 = v_fma(t1, t0, s1);
						k += step;
					}
					*result = v_reduce_sum(s0);
					v_cleanup();
					return k;
				}
				""");
	}

	private static void assertNotExtracted(String file, String before, String after) {
		List<String> extracted = extractedMethods(file, before, after);
		assertEquals(0, extracted.size(), extracted.toString());
	}

	private static void assertExtracted(String file, String before, String after, String methodName) {
		List<String> extracted = extractedMethods(file, before, after);
		assertEquals(1, extracted.size(), extracted.toString());
		assertEquals(true, extracted.get(0).contains(" " + methodName + "("), extracted.toString());
	}

	//the condition of an if statement, whose body is mapped in the calling method, is not mapped to an unrelated negated variable (GitToCampus 8bbdd23d)
	@Test
	public void testUnrelatedNegatedCondition() {
		String before = """
				const matchBuilding = (location: string): Match | null => {
				  if (preferLongName) {
				    const longNameMatch = matchByLongName(location, indexes);
				    if (longNameMatch) return longNameMatch;
				    if (
				      (location.includes(address) || address.includes(location))
				    ) {
				    }
				  }
				  return null;
				};
				""";
		String after = """
				const getShortCodeMatch = (code: string, indexes: Indexes): Match | null => {
				  if (!code) return null;
				  for (const [address, building] of indexes.byAddress.entries()) {
				    if (
				      (location.includes(address) || address.includes(location))
				    ) {
				    }
				  }
				};
				const matchBuilding = (location: string): Match | null => {
				  const matches: Array<Match | null> = [
				    preferShortCode ? getShortCodeMatch(firstCode, indexes) : null,
				  ];
				  return (
				    matchByAddress(location, indexes)
				  );
				};
				""";
		List<String> conditions = new ArrayList<>();
		new GitHistoryRefactoringMinerImpl().detectAtFileContents(Map.of("match.ts", before), Map.of("match.ts", after), new RefactoringHandler() {
			@Override
			public void handle(String commitId, List<Refactoring> refactorings) {
				for(Refactoring refactoring : refactorings) {
					if(refactoring instanceof ExtractOperationRefactoring extract) {
						for(AbstractCodeMapping mapping : extract.getBodyMapper().getMappings()) {
							if(mapping.getFragment1() instanceof CompositeStatementObject) {
								conditions.add(mapping.getFragment1().getString() + " -> " + mapping.getFragment2().getString());
							}
						}
					}
				}
			}
		});
		assertEquals(0, conditions.stream().filter(mapping -> mapping.equals("if(longNameMatch) -> if(!code)")).count(), conditions.toString());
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
