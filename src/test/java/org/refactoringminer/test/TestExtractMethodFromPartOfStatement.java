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

	//the list moved to the class of the extracted method, and the field of the caller has this class as type (TinkersConstruct 71820e57)
	@Test
	public void testReceiverMovedToTargetClass() {
		assertExtracted("Modifier.java", """
				class Modifier {
					List<RecipeMatch> modifierItems = new ArrayList<>();
					void addItem(Block block, int count) {
						modifierItems.add(new Item(new ItemStack(block), count));
					}
				}
				""", """
				class Modifier {
					Registry modifierItems = new Registry();
					void addItem(Block block, int count) {
						modifierItems.addItem(block, count);
					}
				}
				class Registry {
					List<RecipeMatch> items = new ArrayList<>();
					void addItem(Block block, int amountMatched) {
						items.add(new Item(new ItemStack(block), 1, amountMatched));
					}
				}
				""", "addItem");
	}

	//two declarations are replaced with one of the same type, and the new method makes the first call (infinispan 8f446b6d)
	@Test
	public void testDeclarationsReplacedWithCall() {
		assertExtracted("OperationsTest.java", DECLARATIONS.formatted("KernelServices"), SINGLE_DECLARATION.formatted(""), "buildKernelServices");
	}

	@Test
	public void testDeclarationOfOtherType() {
		assertNothingExtracted("OperationsTest.java", DECLARATIONS.formatted("Controller"), SINGLE_DECLARATION.formatted(""));
	}

	@Test
	public void testCallStillInCaller() {
		assertNothingExtracted("OperationsTest.java", DECLARATIONS.formatted("KernelServices"), SINGLE_DECLARATION.formatted("log(getSubsystemXml());"));
	}

	//the type of the receiver is not written (EditorXR f72cd0bb)
	@Test
	public void testReceiverDeclaredWithVar() {
		assertExtracted("Tool.java", VAR_RECEIVER_BEFORE, VAR_RECEIVER_AFTER.formatted("GrabData"), "transferTo");
	}

	//the method initializing the receiver returns another class with a method of the same name (Avalonia fd6f6fff)
	@Test
	public void testReceiverInitializedWithCallReturningOtherType() {
		assertNothingExtracted("Tool.java", VAR_RECEIVER_BEFORE, VAR_RECEIVER_AFTER.formatted("OtherData"));
	}

	//the type of the parameter is a forward reference in quotes (black 0a6396ba)
	@Test
	public void testReceiverWithQuotedPythonType() {
		assertExtracted("ranges.py", """
				class Replacements:
				    def record(self, node):
				        self.nodes.append(node)

				def convert(node):
				    first = first_leaf(node)
				    prefix = first.prefix
				    first.prefix = ""
				    log(prefix)
				""", """
				class Replacements:
				    def record(self, node):
				        self.nodes.append(node)

				    def take_prefix(self, first):
				        prefix = first.prefix
				        first.prefix = ""
				        return prefix

				def convert(node, replacements: "Replacements"):
				    first = first_leaf(node)
				    prefix = replacements.take_prefix(first)
				    log(prefix)
				""", "take_prefix");
	}

	//the extracted code is in a lambda within the condition of a statement (efcore f6a2140e)
	@Test
	public void testLambdaInCondition() {
		assertExtracted("Table.java", LAMBDA_IN_CONDITION.formatted("anyMatch(e -> e.isMapped() || e.hasProperties())", ""),
				LAMBDA_IN_CONDITION.formatted("anyMatch(e -> hasJson(e))", HAS_JSON), "hasJson");
	}

	@Test
	public void testLambdaInConditionReplacedWithMethodReference() {
		assertExtracted("Table.java", LAMBDA_IN_CONDITION.formatted("anyMatch(e -> e.isMapped() || e.hasProperties())", ""),
				LAMBDA_IN_CONDITION.formatted("anyMatch(Table::hasJson)", HAS_JSON), "hasJson");
	}

	private static final String VAR_RECEIVER_BEFORE = """
			class GrabData {
				Transform rayOrigin;
				int count;
			}
			class Tool {
				void transfer(Transform dest) {
					var data = findData();
					data.rayOrigin = dest;
					data.count = data.count + 1;
					lock(dest, this);
				}
			}
			""";

	private static final String VAR_RECEIVER_AFTER = """
			class GrabData {
				Transform rayOrigin;
				int count;
				void transferTo(Transform dest) {
					rayOrigin = dest;
					count = count + 1;
				}
			}
			class Tool {
				void transfer(Transform dest) {
					var data = findData();
					data.transferTo(dest);
					lock(dest, this);
				}
				%s findData() {
					return null;
				}
			}
			""";

	//the added method of another class returns a call on its object, which was made by the caller before, and the type of the object is not written (VRCOSC 4eff3662)
	@Test
	public void testCallOnObjectMovedToItsClass() {
		assertExtracted("Setting.cs", CALL_ON_OBJECT.formatted("pair.Value.Serialise()", ""),
				CALL_ON_OBJECT.formatted("pair.Value.InternalSerialise()", "internal object InternalSerialise() => Serialise();"), "InternalSerialise");
	}

	//the added method calls another overload, and not the operation called by the caller before (hibernate-orm 8577a68e)
	@Test
	public void testCallOfAnotherOverloadOnObject() {
		assertNothingExtracted("Setting.cs", CALL_ON_OBJECT.formatted("pair.Value.Serialise()", ""),
				CALL_ON_OBJECT.formatted("pair.Value.InternalSerialise()", "internal object InternalSerialise() => Serialise(CreateOptions());"));
	}

	//the variable of the caller has the same name as the returned field of the other object (android-client 4a66dec4)
	@Test
	public void testVariableWithNameOfReturnedField() {
		assertNothingExtracted("Client.java", RETURNED_FIELD.formatted("api", ""),
				RETURNED_FIELD.formatted("application.getApi()", "Api getApi() { return api; }"));
	}

	//the returned part differs from the code of the caller only by the argument of the call, and the added method has one more statement (JacksonDatabind 103)
	@Test
	public void testPartWithArgumentInPlaceOfParameter() {
		assertExtracted("Deserializer.java", EXCEPTION_MESSAGE.formatted("e.getMessage()", ""),
				EXCEPTION_MESSAGE.formatted("ClassUtil.exceptionMessage(e)", """
						static String exceptionMessage(Throwable t) {
							if (t instanceof ProcessingException) {
								return ((ProcessingException) t).getOriginalMessage();
							}
							return t.getMessage();
						}
						"""), "exceptionMessage");
	}

	private static final String CALL_ON_OBJECT = """
			namespace App.Modules {
				public class SerialisableModule {
					public SerialisableModule(Module module) {
						module.Settings.ForEach(pair => Settings.Add(pair.Key, %s));
					}
				}
			}
			namespace App.Settings {
				public class ModuleSetting {
					protected object Serialise() { return raw; }
					%s
				}
			}
			""";

	private static final String RETURNED_FIELD = """
			class Client {
				void load(Application application, Api api, int id) {
					show(%s.fetch(id));
				}
			}
			class Application {
				private Api api;
				%s
			}
			""";

	private static final String EXCEPTION_MESSAGE = """
			import util.ClassUtil;

			class Deserializer {
				Object createAndCache(Context context, Type type) {
					try {
						return create(context, type);
					} catch (IllegalArgumentException e) {
						throw MappingException.from(context, %s, e);
					}
				}
			}
			class ClassUtil {
				%s
			}
			""";

	private static final String LAMBDA_IN_CONDITION = """
			class Table {
				List<Column> generate(List<Entry> entries) {
					if (entries.stream().%s) {
						handle(columns);
					}
					return columns;
				}
				%s
			}
			""";

	private static final String HAS_JSON = """
			static boolean hasJson(Entry entry) {
					return entry.isMapped() || entry.hasProperties();
				}
			""";

	private static final String DECLARATIONS = """
			class OperationsTest extends Base {
				void testRead() {
					String subsystemXml = getSubsystemXml();
					%s servicesA = super.installInController(subsystemXml);
					check(servicesA.execute(readOperation));
				}
			}
			""";

	private static final String SINGLE_DECLARATION = """
			class OperationsTest extends Base {
				void testRead() {
					KernelServices services = buildKernelServices();
					check(services.execute(readOperation));
					%s
				}
				KernelServices buildKernelServices() {
					return createKernelServicesBuilder(MANAGEMENT).setSubsystemXml(this.getSubsystemXml()).build();
				}
			}
			""";

	//the cast is extended with a mask (Avalonia c9e7d755)
	@Test
	public void testExtendedCast() {
		assertExtracted("Window.cs", """
				class Window {
					bool Handle(IntPtr wParam, int key) {
						if ((SysCommands)wParam == SysCommands.SC_KEYMENU && key <= 0)
							return true;
						return false;
					}
				}
				""", """
				class Window {
					bool Handle(IntPtr wParam, int key) {
						if (GetSysCommand(wParam) == SysCommands.SC_KEYMENU && key <= 0)
							return true;
						return false;
					}
					private static SysCommands GetSysCommand(IntPtr wParam) => (SysCommands)(ToInt32(wParam) & 0xfff0);
				}
				""", "GetSysCommand");
	}

	//the cast stays in the caller, and the length is checked in the extracted method (netty 3bacc2d5)
	@Test
	public void testAssignedValueWithAddedCheck() {
		assertExtracted("Message.java", """
				class Message {
					short keyLength;
					Message(ByteBuf key) {
						keyLength = key == null ? 0 : (short) key.readableBytes();
					}
				}
				""", """
				class Message {
					short keyLength;
					Message(ByteBuf key) {
						keyLength = (short) checkKeyLength(key);
					}
					private static int checkKeyLength(ByteBuf key) {
						return key == null ? 0 : ObjectUtil.checkInRange(key.readableBytes(), 0, 0xFFFF, "key length");
					}
				}
				""", "checkKeyLength");
	}

	//the version has one more part, and is passed with another name (efcore 53c6a1cb)
	@Test
	public void testExtendedInterpolatedString() {
		assertExtracted("Connection.cs", """
				class Connection {
					void GetSchema(DataTable table) {
						var serverVersion = new Version(ServerVersion);
						var normalizedVersion = $"{serverVersion.Major:00}.{serverVersion.Minor:000}";
						table.Rows.Add(serverVersion, normalizedVersion);
					}
				}
				""", """
				class Connection {
					void GetSchema(DataTable table) {
						var serverVersion = new Version(ServerVersion);
						var normalizedVersion = GetNormalizedVersion(serverVersion);
						table.Rows.Add(serverVersion, normalizedVersion);
					}
					static string GetNormalizedVersion(Version version)
						=> $"{version.Major:00}.{version.Minor:000}.{(version.Revision < 0 ? 0 : version.Revision):0000}";
				}
				""", "GetNormalizedVersion");
	}

	//the field has a default value in the extracted method (jfinal 881baed8)
	@Test
	public void testFieldWithDefaultValue() {
		assertExtracted("Validator.java", """
				class Validator {
					String datePattern;
					void validateDate(String value) {
						Date temp = new SimpleDateFormat(datePattern).parse(value);
						check(temp);
					}
				}
				""", """
				class Validator {
					String datePattern;
					void validateDate(String value) {
						Date temp = new SimpleDateFormat(getDatePattern()).parse(value);
						check(temp);
					}
					String getDatePattern() {
						return datePattern != null ? datePattern : DEFAULT_DATE_PATTERN;
					}
				}
				""", "getDatePattern");
	}

	//the caller calls a new overload, which calls the old one (flink d6a4eb96)
	@Test
	public void testCallReplacedWithOverload() {
		assertNothingExtracted("Dispatcher.java", """
				class Dispatcher {
					void schedule(JobID jobID) {
						run(getExecutor(), this::check);
					}
					Executor getExecutor() {
						return executor;
					}
				}
				""", """
				class Dispatcher {
					void schedule(JobID jobID) {
						run(getExecutor(jobID), this::check);
					}
					Executor getExecutor() {
						return executor;
					}
					Executor getExecutor(JobID jobID) {
						return MdcUtils.scopeToJob(jobID, getExecutor());
					}
				}
				""");
	}

	//the filter is converted to a query in the new method (hibernate-search a2024e11)
	@Test
	public void testConvertedField() {
		assertNothingExtracted("Aggregation.java", """
				class Aggregation {
					Query nestedFilter;
					void create(Context context) {
						provider = context.createProvider(path, nestedFilter);
					}
				}
				""", """
				class Aggregation {
					Predicate nestedFilter;
					void create(Context context) {
						provider = context.createProvider(path, toNestedFilterQuery(context));
					}
					private Query toNestedFilterQuery(Context filterContext) {
						return nestedFilter == null ? null : nestedFilter.toQuery(filterContext);
					}
				}
				""");
	}

	//the old call is made on another object (jenkins cf080960)
	@Test
	public void testCallWithTheSameNameOnOtherObject() {
		assertNothingExtracted("User.java", """
				class User {
					void rekey() {
						File[] subdirectories = getRootDir().listFiles();
						migrate(subdirectories);
					}
				}
				""", """
				class User {
					void rekey() {
						File[] subdirectories = getUsersDirectory().listFiles();
						migrate(subdirectories);
					}
					static File getUsersDirectory() {
						return new File(Jenkins.get().getRootDir(), "users");
					}
				}
				""");
	}

	//a method reference is not the old call (cassandra 35668435)
	@Test
	public void testMethodReferenceWithTheNameOfTheCall() {
		assertNothingExtracted("Resolver.java", """
				class Resolver {
					void get(String name, List<Function> candidates) {
						throw new InvalidRequestException(String.format("Invalid call to function %s (known: %s)", name, toString(candidates)));
					}
				}
				""", """
				class Resolver {
					void get(String name, List<Function> candidates) {
						throw new InvalidRequestException(String.format("Invalid call to function %s (known: %s)", name, format(candidates)));
					}
					private static String format(Collection<Function> funs) {
						return funs.stream().map(Function::toString).collect(joining(", "));
					}
				}
				""");
	}

	private static final String PARSE_WITH_CLOSURE = """
			fn parse(errors: &[ParseError]) -> bool {
			    let malformed = errors.first().is_some_and(|e| match e {
			        ParseError::Unclosed(right) if *right == ")" => true,
			        ParseError::Unbalanced(left, right) if *left == "(" && *right == ")" => true,
			        _ => false,
			    });
			    malformed
			}
			""";

	//the closure is replaced with a function passed by its name (nushell 973c5909)
	@Test
	public void testClosureReplacedWithFunctionName() {
		assertExtracted("parse.rs", PARSE_WITH_CLOSURE, """
				fn is_unmatched(error: &ParseError) -> bool {
				    match error {
				        ParseError::Unclosed(right) => *right == ")",
				        ParseError::Unbalanced(left, right) => *left == "(" && *right == ")",
				        _ => false,
				    }
				}
				fn parse(errors: &[ParseError]) -> bool {
				    let malformed = errors.first().is_some_and(is_unmatched);
				    malformed
				}
				""", "is_unmatched");
	}

	//the argument is the parameter of a closure, which has the name of the added function
	@Test
	public void testClosureParameterWithTheNameOfAFunction() {
		assertNothingExtracted("parse.rs", PARSE_WITH_CLOSURE, """
				fn is_unmatched(error: &ParseError) -> bool {
				    match error {
				        ParseError::Unclosed(right) => *right == ")",
				        ParseError::Unbalanced(left, right) => *left == "(" && *right == ")",
				        _ => false,
				    }
				}
				fn parse(errors: &[ParseError]) -> bool {
				    let malformed = errors.first().is_some_and(|is_unmatched| check(is_unmatched));
				    malformed
				}
				""");
	}

	//the exception filter of a catch clause is replaced with a call (jellyfin 9266d45b)
	@Test
	public void testExceptionFilter() {
		assertExtracted("Connection.cs", """
				class Connection {
				    void Receive() {
				        try {
				            socket.Receive(memory);
				        }
				        catch (Exception ex) when (ex is SocketException or ObjectDisposedException) {
				            logger.LogWarning(ex.Message);
				        }
				    }
				}
				""", """
				class Connection {
				    void Receive() {
				        try {
				            socket.Receive(memory);
				        }
				        catch (Exception ex) when (IsConnectionGone(ex)) {
				            logger.LogWarning(ex.Message);
				        }
				    }
				    private static bool IsConnectionGone(Exception ex) => ex is SocketException or ObjectDisposedException;
				}
				""", "IsConnectionGone");
	}

	//the getter is declared in a new class between the class and its superclass (commons-io 812d8a4b)
	@Test
	public void testGetterInInsertedSuperclass() {
		String stream = """
				class Stream {
					static class Builder extends %s {
						%s
						Stream get() {
							return new Stream(getInputStream(), %s);
						}
					}
				%s}
				""";
		assertExtracted("Stream.java", stream.formatted("StreamBuilder<Stream, Builder>", "private long maxCount = EOF;", "maxCount", ""),
				stream.formatted("AbstractBuilder<Builder>", "", "getMaxCount()", """
					static abstract class AbstractBuilder<T extends AbstractBuilder<T>> extends StreamBuilder<Stream, T> {
						private long maxCount = EOF;
						long getMaxCount() {
							return maxCount;
						}
					}
				"""), "getMaxCount");
	}

	//the bodies of both functions are a single expression, which does not make them identical (pydantic 06092def)
	@Test
	public void testFunctionsWithExpressionAsBody() {
		assertExtracted("extra.rs", """
				struct State {
				    guard: Guard,
				}
				impl State {
				    pub fn recursion_guard(&mut self, id: usize) -> PyResult<Guard> {
				        Guard::new(self, id).map_err(|e| match e {
				            RecursionError::Depth => PyValueError::new_err("Maximum depth exceeded"),
				            RecursionError::Cyclic => PyValueError::new_err("Circular reference detected"),
				        })
				    }
				}
				""", """
				struct State {
				    guard: Guard,
				}
				fn depth_exceeded_error() -> PyErr {
				    PyValueError::new_err("Maximum depth exceeded")
				}
				impl State {
				    pub fn recursion_guard(&mut self, id: usize) -> PyResult<Guard> {
				        Guard::new(self, id).map_err(|e| match e {
				            RecursionError::Depth => depth_exceeded_error(),
				            RecursionError::Cyclic => PyValueError::new_err("Circular reference detected"),
				        })
				    }
				}
				""", "depth_exceeded_error");
	}

	@Test
	public void testKotlinFunctionsWithExpressionAsBody() {
		assertExtracted("Report.kt", """
				class Report(val names: List<String>) {
				    fun render(): String = "Report: " + names.filter { it.isNotBlank() }.joinToString(", ")
				}
				object Names {
				    val empty = ""
				}
				""", """
				class Report(val names: List<String>) {
				    fun render(): String = "Report: " + Names.joined(names)
				}
				object Names {
				    val empty = ""
				    fun joined(names: List<String>): String = names.filter { it.isNotBlank() }.joinToString(", ")
				}
				""", "joined");
	}

	//only isPartSeparator() returns the value of the declared variable dotOrSlash (spring-boot 868bba79)
	@Test
	public void testDeclaredValueReturnedByOneOfTheAddedMethods() {
		assertExtracted("Names.java", """
				class Names {
				    static boolean isValid(String name) {
				        boolean start = true;
				        for (int i = 0; i < name.length(); i++) {
				            char ch = name.charAt(i);
				            boolean dotOrSlash = (ch == '.' || ch == '/');
				            if (start && dotOrSlash) {
				                return false;
				            }
				            start = dotOrSlash;
				        }
				        return true;
				    }
				}
				""", """
				class Names {
				    static boolean isValid(String name) {
				        boolean valid = true;
				        for (int i = 0; i < name.length(); i++) {
				            char ch = name.charAt(i);
				            if (isPartSeparator(ch)) {
				                if (!valid || i == 0) {
				                    return false;
				                }
				                valid = true;
				                continue;
				            }
				            valid = valid && !isEscaped(ch);
				        }
				        return true;
				    }
				    private static boolean isEscaped(char ch) {
				        return ch == ':' || ch == '@';
				    }
				    private static boolean isPartSeparator(char ch) {
				        return ch == '.' || ch == '/';
				    }
				}
				""", "isPartSeparator");
	}

	//the value of an increment statement is not used (neo4j 4712de47)
	@Test
	public void testPrefixIncrementStatementToPostfix() {
		for(String operator : List.of("++", "--")) {
			assertExtracted("Iterations.java", """
					class Iterations {
					    int total = 0;
					    int run(int max) {
					        int local = 0;
					        while (local < max) {
					            local = step(local);
					            %stotal;
					        }
					        return local;
					    }
					}
					""".formatted(operator), """
					class Iterations {
					    int total = 0;
					    int run(int max) {
					        int local = 0;
					        while (local < max) {
					            local = step(local);
					            updateTotal();
					        }
					        return local;
					    }
					    void updateTotal() {
					        total%s;
					    }
					}
					""".formatted(operator), "updateTotal");
		}
	}

	private static final String PREDICATE_BEFORE = """
			class Dialect {
			    void update(String primaryKey, Map<String, Object> columns, StringBuilder sql) {
			        for (Entry<String, Object> e : columns.entrySet()) {
			            String colName = e.getKey();
			            if (!primaryKey.equalsIgnoreCase(colName)) {
			                sql.append(colName).append(" = ? ");
			            }
			        }
			    }
			}
			""";

	private static final String PREDICATE_AFTER = """
			class Dialect {
			    void update(String[] pKeys, Map<String, Object> columns, StringBuilder sql) {
			        for (Entry<String, Object> e : columns.entrySet()) {
			            String colName = e.getKey();
			            if (!isPrimaryKey(colName, pKeys)) {
			                sql.append(colName).append(" = ? ");
			            }
			        }
			    }
			    boolean isPrimaryKey(String colName, String[] pKeys) {
			        for (String pKey : pKeys)
			            if (%s)
			                return true;
			        return false;
			    }
			}
			""";

	//the condition returning true is the value of the added method, with swapped operands for the elements of an array (jfinal 881baed8)
	@Test
	public void testConditionReturningTrue() {
		assertExtracted("Dialect.java", PREDICATE_BEFORE, PREDICATE_AFTER.formatted("colName.equalsIgnoreCase(pKey)"), "isPrimaryKey");
		assertExtracted("Dialect.java", PREDICATE_BEFORE, PREDICATE_AFTER.formatted("pKey.equalsIgnoreCase(colName)"), "isPrimaryKey");
	}

	//the condition returning true is another one
	@Test
	public void testAnotherConditionReturningTrue() {
		assertNothingExtracted("Dialect.java", PREDICATE_BEFORE, PREDICATE_AFTER.formatted("colName.startsWith(pKey)"));
		assertNothingExtracted("Dialect.java", PREDICATE_BEFORE, PREDICATE_AFTER.formatted("pKey.equalsIgnoreCase(defaultKey)"));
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
					if(refactoring.getRefactoringType().equals(RefactoringType.EXTRACT_OPERATION) || refactoring.getRefactoringType().equals(RefactoringType.EXTRACT_AND_MOVE_OPERATION)) {
						extracted.add(refactoring.toString());
					}
				}
			}
		});
		return extracted;
	}
}
