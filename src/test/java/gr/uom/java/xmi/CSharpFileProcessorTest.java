package gr.uom.java.xmi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.refactoringminer.api.Refactoring;

import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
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

	private static UMLClass classNamed(UMLModel model, String name) {
		return model.getClassList().stream().filter(c -> c.getName().equals(name)).findFirst().orElseThrow(() -> new AssertionError(name + " in " + model.getClassList()));
	}

	@Test
	public void classesFollowTheJavaModel() {
		UMLModel model = model(CART);
		assertEquals(Set.of("Shop.Orders.Cart", "Shop.Orders.Cart.State", "Shop.Orders.Cart.Line", "Shop.Orders.IItem", "Shop.Orders.Point"),
				model.getClassList().stream().map(UMLClass::getName).collect(Collectors.toSet()));
		UMLClass cart = classNamed(model, "Shop.Orders.Cart");
		assertEquals("Shop.Orders", cart.getPackageName());
		assertEquals("EntityBase", cart.getSuperclass().toString());
		assertEquals("[IDisposable]", cart.getImplementedInterfaces().toString());
		assertTrue(cart.isFinal());
		assertEquals(Visibility.PUBLIC, cart.getVisibility());
		assertEquals("T", cart.getTypeParameters().get(0).getName());
		assertEquals("Serializable", cart.getAnnotations().get(0).getTypeName());
		assertEquals(3, cart.getImportedTypes().size());
		//the documentation comment is the Javadoc of the class, not one of its comments
		assertEquals("/// <summary>A cart.</summary>", cart.getJavadoc().getFullText());
		assertTrue(cart.getComments().isEmpty(), cart.getComments().toString());

		assertTrue(classNamed(model, "Shop.Orders.IItem").isInterface());
		assertTrue(classNamed(model, "Shop.Orders.Point").isStruct());
		assertTrue(classNamed(model, "Shop.Orders.Point").getSuperclass() == null);
		assertTrue(classNamed(model, "Shop.Orders.Cart.State").isEnum());
		assertEquals(List.of("Open", "Closed"), classNamed(model, "Shop.Orders.Cart.State").getAttributes().stream().map(UMLAttribute::getName).toList());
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
}
