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

	//the refactorings that need no statement mapping; the method-level ones wait for the statements and expressions of step 4 of documentation/csharp-spike.md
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
}
