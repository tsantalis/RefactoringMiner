package gr.uom.java.xmi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.refactoringminer.api.Refactoring;

import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.diff.UMLModelDiff;

public class CSharpFileProcessorTest {
	private static final String FILE = "src/Shop/Cart.cs";

	private static final String CART = """
			using System;
			using System.Collections.Generic;
			using Json = Newtonsoft.Json;

			namespace Shop.Orders;

			/// <summary>A cart.</summary>
			[Serializable]
			public sealed class Cart<T> : EntityBase, IDisposable where T : IItem
			{
			    private readonly List<T> items = new();
			    public const int Limit = 10;

			    public string Owner { get; private set; } = "";
			    public int Count => items.Count;
			    public decimal Discount
			    {
			        get { return discount; }
			        set { discount = Math.Max(0, value); }
			    }
			    private decimal discount;

			    public Cart(string owner) { Owner = owner; }

			    ~Cart() { }

			    public void Add(T item, int quantity = 1)
			    {
			        if (items.Count < Limit)
			        {
			            items.Add(item);
			        }
			    }

			    public bool TryGet(int index, out T item) => (item = items[index]) != null;

			    public static Cart<T> operator +(Cart<T> cart, T item) { cart.Add(item); return cart; }

			    public void Dispose() { }

			    public enum State { Open, Closed = 2 }

			    private record Line(T Item, int Quantity);
			}

			public interface IItem
			{
			    string Name { get; }
			    void Print();
			}

			public struct Point : IEquatable<Point>
			{
			    public int X;
			}
			""";

	private static UMLModel model(String content) {
		return new UMLModelASTReader(Map.of(FILE, content), Set.of(), false).getUmlModel();
	}

	//the directives outside the types belong to the module class of the file, and the directives in a type to the innermost type,
	//each located as its node in the AST diff tree: an #if group as its preproc_if node from #if to #endif
	@Test
	public void directivesBelongToTheModuleClassOrTheirInnermostType() {
		String content = """
				#region License
				// MIT
				#endregion
				#if HAVE_DYNAMIC
				namespace Shop
				{
				    public class Cart
				    {
				        #region Fields
				        private int count;
				        #endregion
				        public void Add()
				        {
				#if DEBUG
				            count++;
				#else
				            count += 1;
				#endif
				        }
				    }
				}
				#endif
				""";
		UMLModel model = model(content);
		UMLClass module = model.getClassList().stream().filter(UMLClass::isModule).findFirst().orElseThrow();
		assertEquals(List.of("#region License", "#endregion", "#if HAVE_DYNAMIC", "#endif"), module.getPreprocessorStatements().stream().map(Object::toString).toList());
		UMLClass cart = classNamed(model, "Shop.Cart");
		assertEquals(List.of("#region Fields", "#endregion", "#if DEBUG", "#else", "#endif"), cart.getPreprocessorStatements().stream().map(Object::toString).toList());
		UMLPreprocessorStatement ifGroup = module.getPreprocessorStatements().get(2);
		assertEquals(content.indexOf("#if HAVE_DYNAMIC"), ifGroup.getLocationInfo().getStartOffset());
		assertEquals(content.lastIndexOf("#endif") + "#endif".length(), ifGroup.getLocationInfo().getEndOffset());
		assertEquals(Optional.of("Add"), cart.getPreprocessorStatements().get(2).getEnclosingFunction());
		assertTrue(cart.getPreprocessorStatements().get(3).getPrevious().get() == cart.getPreprocessorStatements().get(2));
	}

	private static UMLClass classNamed(UMLModel model, String name) {
		return model.getClassList().stream().filter(c -> c.getName().equals(name)).findFirst().orElseThrow(() -> new AssertionError(name + " in " + model.getClassList()));
	}

	@Test
	public void classesFollowTheJavaModel() {
		UMLModel model = model(CART);
		assertEquals(Set.of("Shop.Orders.Cart", "Shop.Orders.Cart.State", "Shop.Orders.Cart.Line", "Shop.Orders.IItem", "Shop.Orders.Point"),
				model.getClassList().stream().filter(c -> !c.isModule()).map(UMLClass::getName).collect(Collectors.toSet()));
		//the module class of the file, which holds the directives outside the types
		assertEquals(List.of("Cart"), model.getClassList().stream().filter(UMLClass::isModule).map(UMLClass::getName).toList());
		UMLClass cart = classNamed(model, "Shop.Orders.Cart");
		assertEquals("Shop.Orders", cart.getPackageName());
		assertEquals("EntityBase", cart.getSuperclass().toString());
		assertEquals("[IDisposable]", cart.getImplementedInterfaces().toString());
		assertTrue(cart.isFinal());
		assertEquals(Visibility.PUBLIC, cart.getVisibility());
		assertEquals("T", cart.getTypeParameters().get(0).getName());
		assertEquals("Serializable", cart.getAnnotations().get(0).getTypeName());
		assertEquals(3, cart.getImportedTypes().size());
		//the documentation comment is the Javadoc of the class
		assertEquals("/// <summary>A cart.</summary>", cart.getJavadoc().getFullText());
		//the /// lines are also comments of the declaration, so that the AST diff matches them line by line
		assertEquals(List.of("/// <summary>A cart.</summary>"), cart.getComments().stream().map(UMLComment::getFullText).toList());

		assertTrue(classNamed(model, "Shop.Orders.IItem").isInterface());
		assertTrue(classNamed(model, "Shop.Orders.Point").isStruct());
		assertTrue(classNamed(model, "Shop.Orders.Point").getSuperclass() == null);
		assertTrue(classNamed(model, "Shop.Orders.Cart.State").isEnum());
		assertEquals(List.of("Open", "Closed"), classNamed(model, "Shop.Orders.Cart.State").getEnumConstants().stream().map(UMLAttribute::getName).toList());
		assertTrue(classNamed(model, "Shop.Orders.Cart.Line").isRecord());
	}

	@Test
	public void fieldsAndPropertiesAreAttributes() {
		UMLClass cart = classNamed(model(CART), "Shop.Orders.Cart");
		Map<String, UMLAttribute> attributes = cart.getAttributes().stream().collect(Collectors.toMap(UMLAttribute::getName, a -> a));
		assertEquals(Set.of("items", "Limit", "Owner", "Count", "Discount", "discount"), attributes.keySet());
		UMLAttribute items = attributes.get("items");
		assertEquals("List<T>", items.getType().toString());
		assertTrue(items.isFinal());
		assertEquals(Visibility.PRIVATE, items.getVisibility());
		assertTrue(attributes.get("Limit").isStatic());
		//auto-implemented accessors have no bodies, so they are not operations
		assertFalse(attributes.get("Owner").getCustomGetter().isPresent());
		assertTrue(attributes.get("Count").getCustomGetter().isPresent());
		assertTrue(attributes.get("Discount").getCustomGetter().isPresent());
		assertTrue(attributes.get("Discount").getCustomSetter().isPresent());
		assertEquals("value", attributes.get("Discount").getCustomSetter().get().getParameterNameList().get(0));
	}

	@Test
	public void membersAreOperations() {
		UMLClass cart = classNamed(model(CART), "Shop.Orders.Cart");
		Map<String, UMLOperation> operations = cart.getOperations().stream().collect(Collectors.toMap(UMLOperation::getName, o -> o));
		assertEquals(Set.of("Cart", "~Cart", "Add", "TryGet", "operator +", "Dispose"), operations.keySet());
		assertTrue(operations.get("Cart").isConstructor());
		UMLOperation add = operations.get("Add");
		assertEquals(List.of("item", "quantity"), add.getParameterNameList());
		assertEquals("T", add.getParameterTypeList().get(0).toString());
		assertEquals("int", add.getParameterTypeList().get(1).toString());
		assertEquals(Visibility.PUBLIC, add.getVisibility());
		assertNotNull(add.getBody());
		assertEquals("public void Add(T item, int quantity = 1)\n    {", add.getActualSignature());
		UMLOperation tryGet = operations.get("TryGet");
		assertEquals("bool", tryGet.getReturnParameter().getType().toString());
		assertEquals("out", tryGet.getParameters().get(1).getKind());
		assertTrue(operations.get("operator +").isStatic());
	}

	@Test
	public void classLevelRefactoringsAreDetected() throws Exception {
		String changed = CART.replace("namespace Shop.Orders;", "namespace Shop.Checkout;")
				.replace("public struct Point", "public struct Vector")
				.replace("private decimal discount;", "private double discount;");
		UMLModelDiff diff = model(CART).diff(model(changed));
		List<String> refactorings = diff.getRefactorings().stream().map(Refactoring::toString).toList();
		assertTrue(refactorings.contains("Move Class\tShop.Orders.Cart moved to Shop.Checkout.Cart"), refactorings.toString());
		assertTrue(refactorings.contains("Move And Rename Class\tShop.Orders.Point moved and renamed to Shop.Checkout.Vector"), refactorings.toString());
		assertTrue(refactorings.contains("Change Attribute Type\tdiscount : decimal to discount : double in class Shop.Checkout.Cart"), refactorings.toString());
	}

	private static final String ORDERS = """
			namespace Shop;

			public class Orders
			{
			    private readonly Dictionary<string, Order> cache = new();

			    [HttpGet("orders/{id}")]
			    public decimal Total(string id, int count)
			    {
			        var order = cache[id];
			        if (order is null || count <= 0)
			        {
			            throw new ArgumentException(nameof(id));
			        }
			        decimal sum = 0;
			        foreach (var line in order.Lines)
			        {
			            sum += line.Price * line.Quantity;
			        }
			        return sum * count;
			    }
			}
			""";

	//the statements follow the Java model: a foreach is an enhanced for, a declaration declares its variables in the enclosing block, and a call is a call whatever the case of its name
	@Test
	public void bodiesFollowTheJavaModel() {
		UMLClass orders = classNamed(model(ORDERS), "Shop.Orders");
		UMLAttribute cache = orders.getAttributes().get(0);
		assertEquals("new()", cache.getVariableDeclaration().getInitializer().getString());
		assertEquals(1, cache.getVariableDeclaration().getInitializer().getCreations().size());
		UMLOperation total = orders.getOperations().get(0);
		List<String> leaves = total.getBody().getCompositeStatement().getLeaves().stream().map(AbstractCodeFragment::getString).toList();
		assertEquals(List.of("var order = cache[id];\n", "throw new ArgumentException(nameof(id));\n", "decimal sum = 0;\n", "sum += line.Price * line.Quantity;\n", "return sum * count;\n"), leaves);
		List<LocationInfo.CodeElementType> composites = total.getBody().getCompositeStatement().getInnerNodes().stream().map(c -> c.getLocationInfo().getCodeElementType()).toList();
		assertEquals(List.of(LocationInfo.CodeElementType.BLOCK, LocationInfo.CodeElementType.IF_STATEMENT, LocationInfo.CodeElementType.BLOCK,
				LocationInfo.CodeElementType.ENHANCED_FOR_STATEMENT, LocationInfo.CodeElementType.BLOCK), composites);
		AbstractCodeFragment sum = total.getBody().getCompositeStatement().getLeaves().get(2);
		VariableDeclaration declaration = sum.getVariableDeclarations().get(0);
		assertEquals("sum : decimal", declaration.toString());
		assertEquals(LocationInfo.CodeElementType.VARIABLE_DECLARATION_STATEMENT, declaration.getLocationInfo().getCodeElementType());
		assertTrue(declaration.getScope().subsumes(total.getBody().getCompositeStatement().getLeaves().get(4).getLocationInfo()));
		AbstractCodeFragment throwStatement = total.getBody().getCompositeStatement().getLeaves().get(1);
		assertEquals("nameof(id)", throwStatement.getMethodInvocations().get(0).getString());
		assertEquals("new ArgumentException(nameof(id))", throwStatement.getCreations().get(0).getString());
	}

	private static final String OBJECT_INITIALIZERS = """
			namespace Shop;

			public class Pipes
			{
			    public void Create(string script)
			    {
			        var a = new Pipe { Program = "/bin/sh",
			            Args = new[] { "-c", script } };
			        var b = new Pipe(1) { Program = script };
			        Pipe c = new() { ["key"] = script };
			        var d = new List<string> { script };
			        var e = new { Program = script, a.Args };
			        var f = d.Select(x => new { Name = x });
			        var g = d.Where(x => true);
			    }
			}
			""";

	//the members set by an object initializer are arguments of the creation, unlike the elements of a collection initializer
	@Test
	public void objectInitializerMembersAreArguments() {
		List<AbstractCodeFragment> leaves = classNamed(model(OBJECT_INITIALIZERS), "Shop.Pipes").getOperations().get(0).getBody().getCompositeStatement().getLeaves();
		List<List<String>> arguments = leaves.subList(0, 4).stream().map(leaf -> leaf.creationCoveringEntireFragment() != null ? leaf.creationCoveringEntireFragment() : leaf.getCreations().get(0)).map(AbstractCall::arguments).toList();
		assertEquals(List.of("Program = \"/bin/sh\"", "Args = new[] { \"-c\", script }"), arguments.get(0));
		assertEquals(List.of("1", "Program = script"), arguments.get(1));
		assertEquals(List.of("[\"key\"] = script"), arguments.get(2));
		assertEquals(List.of(), arguments.get(3));
		//a target-typed creation keeps its parentheses, unlike an anonymous object
		assertEquals("Pipe c = new() { [\"key\"] = script };\n", leaves.get(2).getString());
		assertEquals("var e = new { Program = script, a.Args };\n", leaves.get(4).getString());
		assertEquals(List.of(), leaves.get(4).getCreations());
		assertEquals(List.of("e", "script", "a.Args", "a"), leaves.get(4).getVariables().stream().map(LeafExpression::getString).toList());
		assertEquals(List.of("Program", "Args"), leaves.get(4).getAnonymousClassDeclarations().get(0).getAnonymousClass().getAttributes().stream().map(UMLAttribute::getName).toList());
		//an anonymous object and a literal are the expressions of their lambdas
		assertEquals("new { Name = x }", leaves.get(5).getLambdas().get(0).getExpression().getString());
		assertEquals("true", leaves.get(6).getLambdas().get(0).getExpression().getString());
	}

	private static final String KEYWORD_BLOCKS = """
			namespace Shop;

			public class Buffer
			{
			    public int Fill(byte[] bytes, int total, int step)
			    {
			        checked
			        {
			            total += step;
			        }
			        unsafe
			        {
			            fixed (byte* p = bytes)
			            {
			                *p = 1;
			            }
			        }
			        return total;
			    }
			}
			""";

	//checked, unchecked and unsafe blocks are composites of their own kind, whose statements are their children
	@Test
	public void keywordBlocksAreCompositesOfTheirOwnKind() {
		UMLOperation fill = classNamed(model(KEYWORD_BLOCKS), "Shop.Buffer").getOperations().get(0);
		CompositeStatementObject body = fill.getBody().getCompositeStatement();
		List<String> composites = body.getInnerNodes().stream().map(AbstractCodeFragment::getString).toList();
		assertEquals(List.of("checked {", "{", "with(fixed byte* p = bytes)", "unsafe {", "{"), composites);
		CompositeStatementObject checked = (CompositeStatementObject)body.getStatements().get(0);
		assertEquals(LocationInfo.CodeElementType.CHECKED_STATEMENT, checked.getLocationInfo().getCodeElementType());
		assertEquals("total += step;\n", checked.getStatements().get(0).getString());
		assertEquals(7, checked.getLocationInfo().getStartLine());
		assertEquals(LocationInfo.CodeElementType.UNSAFE_STATEMENT, body.getStatements().get(1).getLocationInfo().getCodeElementType());
	}

	//a checked block becoming unchecked is a changed composite, as the overflow context of the same statements changes
	@Test
	public void checkedBlockBecomingUncheckedIsMapped() throws Exception {
		List<String> mapped = mappings(KEYWORD_BLOCKS, KEYWORD_BLOCKS.replace("checked", "unchecked"));
		assertTrue(mapped.contains("checked { -> unchecked {"), mapped.toString());
		assertTrue(mapped.contains("total += step; -> total += step;"), mapped.toString());
	}

	//an unsafe block losing its keyword is a changed composite, whose statements stay mapped
	@Test
	public void unsafeBlockBecomingPlainBlockIsMapped() throws Exception {
		List<String> mapped = mappings(KEYWORD_BLOCKS, KEYWORD_BLOCKS.replace("unsafe\n", ""));
		assertTrue(mapped.contains("unsafe { -> {"), mapped.toString());
		assertTrue(mapped.contains("*p = 1; -> *p = 1;"), mapped.toString());
	}

	//a keyword block with only simple statements is mapped to a block of another kind, also when its statements change
	@Test
	public void keywordBlockWithSimpleStatementsIsMapped() throws Exception {
		String before = KEYWORD_BLOCKS.replace("total += step;", "Add(step, 1);");
		String changed = before.replace("Add(step, 1);", "Add(step, 2);");
		assertTrue(mappings(before, before.replace("checked\n", "")).contains("checked { -> {"));
		assertTrue(mappings(before.replace("checked\n", ""), before).contains("{ -> checked {"));
		assertTrue(mappings(before, changed.replace("checked\n", "")).contains("checked { -> {"));
		assertTrue(mappings(before, changed.replace("checked", "unchecked")).contains("checked { -> unchecked {"));
	}

	private static List<String> mappings(String before, String after) throws Exception {
		return mappings(model(before).diff(model(after)).getUMLClassDiff("Shop.Buffer").getOperationBodyMapperList().get(0));
	}

	private static List<String> mappings(UMLOperationBodyMapper mapper) {
		return mapper.getMappings().stream().map(m -> m.getFragment1().getString().trim() + " -> " + m.getFragment2().getString().trim()).sorted().toList();
	}

	//the same refactorings as for the same change in Java, including the rename of the variable that receives the result of the extracted method
	@Test
	public void methodLevelRefactoringsAreDetected() throws Exception {
		String changed = """
				namespace Shop;

				public class Orders
				{
				    private readonly Dictionary<string, Order> orders = new();

				    [HttpGet("v2/orders/{id}")]
				    public decimal Total(string id, int count)
				    {
				        var order = orders[id];
				        if (order is null || count <= 0)
				        {
				            throw new ArgumentException(nameof(id));
				        }
				        decimal subtotal = Subtotal(order);
				        return subtotal * count;
				    }

				    private static decimal Subtotal(Order order)
				    {
				        decimal sum = 0;
				        foreach (var line in order.Lines)
				        {
				            sum += line.Price * line.Quantity;
				        }
				        return sum;
				    }
				}
				""";
		UMLModelDiff diff = model(ORDERS).diff(model(changed));
		List<String> refactorings = diff.getRefactorings().stream().map(Refactoring::toString).toList();
		assertTrue(refactorings.contains("Rename Attribute\tcache : Dictionary<string,Order> to orders : Dictionary<string,Order> in class Shop.Orders"), refactorings.toString());
		assertTrue(refactorings.contains("Extract Method\tprivate Subtotal(order Order) : decimal extracted from public Total(id string, count int) : decimal in class Shop.Orders"), refactorings.toString());
		assertTrue(refactorings.contains("Modify Method Annotation\t@HttpGet(\"orders/{id}\") to @HttpGet(\"v2/orders/{id}\") in method public Total(id string, count int) : decimal from class Shop.Orders"), refactorings.toString());
		assertTrue(refactorings.contains("Rename Variable\tsum : decimal to subtotal : decimal in method public Total(id string, count int) : decimal from class Shop.Orders"), refactorings.toString());
		assertEquals(4, refactorings.size(), refactorings.toString());
	}

	private static final String CONDITIONAL = """
			namespace Shop;

			public class Formats
			{
			#if NET20
			    public int Scale(int x)
			    {
			        var y = x * 2;
			        return y;
			    }
			#else
			    public int Scale(int x)
			    {
			        var y = x * 3;
			        return y;
			    }
			#endif

			    public string Kind(object value)
			    {
			        Trace("kind");
			#if DEBUG
			        Log("kind", value);
			#endif
			        if (value is int)
			        {
			            return "int";
			        }
			#if HAVE_BIG_INTEGER
			        else if (value is long)
			        {
			            return "long";
			        }
			#endif
			        else
			        {
			            return "other";
			        }
			    }

			#if DNXCORE50
			    [Theory]
			#endif
			    [TestCase(1)]
			    public void Check(int x)
			    {
			        var names = new[]
			        {
			#if NET20
			            "a",
			            "b"
			#else
			            "c"
			#endif
			        };
			    }
			}
			""";

	//the model has the code of every branch of the #if groups, as for C/C++, and the operations declared in sibling branches are variants
	@Test
	public void conditionalCodeOfEveryBranchIsModelled() {
		UMLClass formats = classNamed(model(CONDITIONAL), "Shop.Formats");
		List<UMLOperation> scales = formats.getOperations().stream().filter(o -> o.getName().equals("Scale")).toList();
		assertEquals(List.of("#if NET20[0]", "#if NET20[1]"), scales.stream().map(UMLOperation::getPreprocessorBranch).toList());
		assertEquals(List.of("var y = x * 2;\n", "var y = x * 3;\n"), scales.stream().map(o -> o.getBody().getCompositeStatement().getLeaves().get(0).getString()).toList());
		UMLOperation kind = formats.getOperations().stream().filter(o -> o.getName().equals("Kind")).findFirst().orElseThrow();
		assertEquals(null, kind.getPreprocessorBranch());
		List<String> statements = kind.getBody().getCompositeStatement().getLeaves().stream().map(AbstractCodeFragment::getString).toList();
		assertEquals(List.of("Trace(\"kind\");\n", "Log(\"kind\", value);\n", "return \"int\";\n", "return \"long\";\n", "return \"other\";\n"), statements);
		UMLOperation check = formats.getOperations().stream().filter(o -> o.getName().equals("Check")).findFirst().orElseThrow();
		assertEquals(List.of("Theory", "TestCase"), check.getAnnotations().stream().map(UMLAnnotation::getTypeName).toList());
		//the branches of the array initializer are items alone but not together ("b" "c"), so only the active branch is code
		assertEquals("var names = new[] { \"c\" };\n", check.getBody().getCompositeStatement().getLeaves().get(0).getString());
	}

	@Test
	public void refactoringsInInactiveBranchesAreDetected() throws Exception {
		String changed = CONDITIONAL.replace("var y = x * 2;\n        return y;", "var z = x * 2;\n        return z;");
		List<String> refactorings = model(CONDITIONAL).diff(model(changed)).getRefactorings().stream().map(Refactoring::toString).toList();
		assertEquals(List.of("Rename Variable\ty : var to z : var in method public Scale(x int) : int from class Shop.Formats"), refactorings);
	}

	private static final String FIELD_VARIANTS = """
			namespace Shop;

			public class Buffer
			{
			#if NET20
			    private int size;
			#else
			    private long size;
			#endif
			    private int count;

			    public long Total()
			    {
			        return size + count;
			    }
			}
			""";

	//the fields declared in sibling branches are variants, as for C/C++, and each one is paired with the variant of its branch
	@Test
	void fieldVariantsArePairedByTheirBranch() throws Exception {
		List<UMLAttribute> sizes = classNamed(model(FIELD_VARIANTS), "Shop.Buffer").getAttributes().stream().filter(a -> a.getName().equals("size")).toList();
		assertEquals(List.of("#if NET20[0]", "#if NET20[1]"), sizes.stream().map(UMLAttribute::getPreprocessorBranch).toList());
		List<String> refactorings = model(FIELD_VARIANTS).diff(model(FIELD_VARIANTS.replace("private int size;", "private short size;"))).getRefactorings().stream().map(Refactoring::toString).toList();
		assertEquals(List.of("Change Attribute Type\tsize : int to size : short in class Shop.Buffer"), refactorings);
		String renamed = FIELD_VARIANTS.replace("private int size;", "private int length;").replace("private long size;", "private long length;").replace("return size", "return length");
		refactorings = model(FIELD_VARIANTS).diff(model(renamed)).getRefactorings().stream().map(Refactoring::toString).sorted().toList();
		assertEquals(List.of("Rename Attribute\tsize : int to length : int in class Shop.Buffer", "Rename Attribute\tsize : long to length : long in class Shop.Buffer"), refactorings);
	}

	//the parts of a partial class, one file each
	private static String part(String members) {
		return "namespace Shop.Core;\n\npublic partial class Cart\n{\n" + members + "}\n";
	}

	private static final String ITEMS = "    private readonly List<Item> items = new();\n\n";
	private static final String RATE = "    private decimal rate = 0.1m;\n\n";
	private static final String TOTAL = """
			    public decimal Total()
			    {
			        var sum = 0m;
			        foreach (var item in items)
			            sum += item.Price * item.Quantity;
			        return sum;
			    }

			""";
	private static final String DISCOUNT = """
			    public decimal Discount(decimal rate)
			    {
			        var total = Total();
			        var discount = total * rate;
			        return Math.Round(discount, 2);
			    }

			""";
	private static final String SCALED = """
			    private decimal Scaled(decimal rate)
			    {
			        var total = Total();
			        return total * rate;
			    }

			""";
	private static final String DISCOUNT_WITH_SCALED = DISCOUNT.replace("        var total = Total();\n        var discount = total * rate;\n", "        var discount = Scaled(rate);\n");

	//the files of the parts in both orders give the same refactorings, as the parts of a partial class have the same name
	private static List<String> partialRefactorings(Map<String, String> before, Map<String, String> after) throws Exception {
		List<String> inOrder = partialRefactorings(new TreeMap<>(before), new TreeMap<>(after));
		List<String> inReverseOrder = partialRefactorings(reversed(before), reversed(after));
		assertEquals(inOrder, inReverseOrder);
		return inOrder;
	}

	private static TreeMap<String, String> reversed(Map<String, String> files) {
		TreeMap<String, String> reversed = new TreeMap<>(Comparator.reverseOrder());
		reversed.putAll(files);
		return reversed;
	}

	private static List<String> partialRefactorings(TreeMap<String, String> before, TreeMap<String, String> after) throws Exception {
		UMLModel model1 = new UMLModelASTReader(before, Set.of(), false).getUmlModel();
		UMLModel model2 = new UMLModelASTReader(after, Set.of(), false).getUmlModel();
		return model1.diff(model2).getRefactorings().stream().map(Refactoring::toString).toList();
	}

	//a part split off with moved members is Extract Partial Class, a part merged back Inline Partial Class, each with the moves of its members;
	//a member moved between existing parts is only a Move Method, and a new part with only new members is no refactoring
	@Test
	void partialClassPartsAreExtractedAndInlined() throws Exception {
		String discount = "Move Method\tpublic Discount(rate decimal) : decimal from class Shop.Core.Cart to public Discount(rate decimal) : decimal from class Shop.Core.Cart";
		assertEquals(List.of(),
				partialRefactorings(Map.of("src/Cart.cs", part(ITEMS + TOTAL), "src/Cart.Pricing.cs", part(DISCOUNT)), Map.of("src/Cart.cs", part(ITEMS + TOTAL), "src/Cart.Pricing.cs", part(DISCOUNT))));
		assertEquals(List.of(discount),
				partialRefactorings(Map.of("src/Cart.cs", part(ITEMS + TOTAL + DISCOUNT), "src/Cart.Pricing.cs", part(SCALED)), Map.of("src/Cart.cs", part(ITEMS + TOTAL), "src/Cart.Pricing.cs", part(DISCOUNT + SCALED))));
		assertEquals(List.of(discount,
				"Move Attribute\tprivate rate : decimal from class Shop.Core.Cart to private rate : decimal from class Shop.Core.Cart",
				"Extract Partial Class\tsrc/Cart.Pricing.cs from class Shop.Core.Cart in src/Cart.cs"),
				partialRefactorings(Map.of("src/Cart.cs", part(ITEMS + RATE + TOTAL + DISCOUNT)), Map.of("src/Cart.cs", part(ITEMS + TOTAL), "src/Cart.Pricing.cs", part(RATE + DISCOUNT))));
		assertEquals(List.of(discount, "Inline Partial Class\tsrc/Cart.Pricing.cs to class Shop.Core.Cart in src/Cart.cs"),
				partialRefactorings(Map.of("src/Cart.cs", part(ITEMS + TOTAL), "src/Cart.Pricing.cs", part(DISCOUNT)), Map.of("src/Cart.cs", part(ITEMS + TOTAL + DISCOUNT))));
		assertEquals(List.of(),
				partialRefactorings(Map.of("src/Cart.cs", part(ITEMS + TOTAL)), Map.of("src/Cart.cs", part(ITEMS + TOTAL), "src/Cart.Pricing.cs", part(DISCOUNT))));
	}

	//calls resolve across parts: a method extracted to or inlined from another part is a move, as a Move Method between parts
	@Test
	void methodsAreExtractedToAndInlinedFromOtherParts() throws Exception {
		assertEquals(List.of("Extract And Move Method\tprivate Scaled(rate decimal) : decimal extracted from public Discount(rate decimal) : decimal in class Shop.Core.Cart & moved to class Shop.Core.Cart"),
				partialRefactorings(Map.of("src/Cart.cs", part(ITEMS + TOTAL), "src/Cart.Pricing.cs", part(DISCOUNT)), Map.of("src/Cart.cs", part(ITEMS + TOTAL + SCALED), "src/Cart.Pricing.cs", part(DISCOUNT_WITH_SCALED))));
		assertEquals(List.of("Move And Inline Method\tprivate Scaled(rate decimal) : decimal moved from class Shop.Core.Cart to class Shop.Core.Cart & inlined to public Discount(rate decimal) : decimal"),
				partialRefactorings(Map.of("src/Cart.cs", part(ITEMS + TOTAL + SCALED), "src/Cart.Pricing.cs", part(DISCOUNT_WITH_SCALED)), Map.of("src/Cart.cs", part(ITEMS + TOTAL), "src/Cart.Pricing.cs", part(DISCOUNT))));
		assertEquals(List.of("Rename Method\tpublic Total() : decimal renamed to public ComputeTotal() : decimal in class Shop.Core.Cart"),
				partialRefactorings(Map.of("src/Cart.cs", part(ITEMS + TOTAL), "src/Cart.Pricing.cs", part(DISCOUNT)),
						Map.of("src/Cart.cs", part(ITEMS + TOTAL.replace("Total()", "ComputeTotal()")), "src/Cart.Pricing.cs", part(DISCOUNT.replace("Total()", "ComputeTotal()")))));
	}

	//the byte order mark before an #if on the first line does not hide the code of the file (EditorXR f72cd0bb TransformTool.cs)
	@Test
	public void byteOrderMarkBeforeDirectiveKeepsTheTypes() {
		UMLModel model = model("\uFEFF#if UNITY_EDITOR\nusing System;\nnamespace Shop.Tools\n{\n\tpublic class Tool\n\t{\n\t\tvoid Use() { }\n\t}\n}\n#endif\n");
		UMLClass tool = classNamed(model, "Shop.Tools.Tool");
		assertEquals(List.of("Use"), tool.getOperations().stream().map(UMLOperation::getName).toList());
	}

	//the marker is in the comments before the code (efcore f6a2140e DbContextModelBuilder.cs, Edda 93d5784b Resources.Designer.cs)
	@Test
	public void generatedFilesAreSkipped() {
		String code = "namespace Shop;\npublic class Tool { }\n";
		assertTrue(CSharpFileProcessor.isGenerated("// <auto-generated />\n" + code));
		assertTrue(CSharpFileProcessor.isGenerated("//----------\r\n// <auto-generated>\r\n//     This code was generated by a tool.\r\n// </auto-generated>\r\n\r\n" + code));
		assertTrue(CSharpFileProcessor.isGenerated("// <autogenerated />\n" + code));
		assertFalse(CSharpFileProcessor.isGenerated(code));
		assertFalse(CSharpFileProcessor.isGenerated("// Copyright\n" + code + "// <auto-generated />\n"));
		assertTrue(model("\uFEFF// <auto-generated />\n" + code).getClassList().isEmpty());
	}

	//code starting with ?? is not C# and has no operations, instead of failing on the missing token before it
	@Test
	public void codeStartingWithCoalescingIsNotParsedAsOperations() {
		assertEquals(null, CSharpFileProcessor.parseOperations(FILE, "?? x"));
	}

	//the branch taken with no symbol defined has only an #error, so the body of the method comes from the first branch (efcore 2b992857 SqliteConnectionTest.cs)
	@Test
	public void branchWithErrorDirectiveIsNotTaken() {
		UMLModel model = model("""
			class Tests
			{
				public void Open()
					=>
			#if E_SQLITE3 || WINSQLITE3
						Unsupported();
			#elif SQLITE3
						Supported();
			#else
			#error Unexpected native library
			#endif

				private void Unsupported() { Handler(e => 1); }
			}
			""");
		UMLClass tests = classNamed(model, "Tests");
		assertEquals(List.of("Open", "Unsupported"), tests.getOperations().stream().map(UMLOperation::getName).toList());
		assertEquals(List.of("Unsupported"), tests.getOperations().get(0).getAllOperationInvocations().stream().map(call -> call.getName()).toList());
	}
}
