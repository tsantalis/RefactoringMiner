package gr.uom.java.xmi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import gr.uom.java.xmi.decomposition.ObjectCreation;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import org.junit.jupiter.api.Test;
import org.refactoringminer.api.Refactoring;

import gr.uom.java.xmi.diff.ChangeVariableTypeRefactoring;

//the changes of a type that are reported in each language, and the locations of the types inside a type (step 0 of documentation/type-model-spike.md);
//the changes that are not reported yet are listed as gaps, so that the test fails when a gap is closed and its line should be deleted
public class TypeChangeTest {
	private static final String PARAMETER = "Change Parameter Type", RETURN = "Change Return Type", FIELD = "Change Attribute Type", VARIABLE = "Change Variable Type";

	@Test
	public void java() throws Exception {
		Map<String, String> code = code("class C { int f(%s m) { int n = g(m); return n; } }", "class C { %s f(int m) { int n = g(m); return h(n); } }",
				"class C { %s m; int f() { int n = g(m); return n; } }", "class C { int f() { %s m = h(); int n = g(m); return n; } }");
		check("a/A.java", code, """
				int ==> long
				List<A> ==> List<B>
				Map<K,List<A>> ==> Map<K,List<B>>
				A[] ==> A[][]
				A[] ==> A
				java.util.List<A> ==> java.awt.List<A>
				List<? extends A> ==> List<? super A>
				List<?> ==> List<A>
				List<?> ==> List<? extends A>
				Map<K,List<? super A>> ==> Map<K,List<?>>
				Outer.A ==> Outer.B
				Outer.A<X> ==> Outer.A<Y>
				Outer<X>.A<Y> ==> Outer<X>.A<Z>
				""", Map.of());
	}

	@Test
	public void kotlin() throws Exception {
		Map<String, String> code = code("fun f(m: %s): Int { val n = g(m)\n return n }", "fun f(m: Int): %s { val n = g(m)\n return h(n) }",
				"class C { val m: %s = q()\n fun f(): Int { val n = g(m)\n return n } }", "fun f(): Int { val m: %s = q()\n val n = g(m)\n return n }");
		check("a/a.kt", code, """
				Int ==> Long
				List<A> ==> List<B>
				Map<K, List<A>> ==> Map<K, List<B>>
				A? ==> A
				List<A?> ==> List<A>
				List<A>? ==> List<A>
				Array<A> ==> List<A>
				(A) -> B ==> (A) -> C
				(A) -> B ==> (A, A) -> B
				((A) -> B)? ==> (A) -> B
				A.(X) -> B ==> C.(X) -> B
				suspend (A) -> B ==> (A) -> B
				(suspend (A) -> B)? ==> suspend (A) -> B
				(A) -> B? ==> ((A) -> B)?
				((A) -> B).(X) -> C ==> (A) -> B
				Outer<A?>.B ==> Outer<A>.B
				Outer.A? ==> Outer.A
				List<out A> ==> List<A>
				List<out A> ==> List<in A>
				Outer.A ==> Outer.B
				Outer.A<X> ==> Outer.A<Y>
				A & Any ==> A
				List<*> ==> List<A>
				@Composable (A) -> B ==> (A) -> B
				""", everywhere("@Composable (A) -> B ==> (A) -> B"));
	}

	@Test
	public void typeScript() throws Exception {
		Map<String, String> code = code("function f(m: %s): number { const n = g(m); return n; }", "function f(m: number): %s { const n = g(m); return h(n); }",
				"class C { m: %s; f(): number { const n = g(this.m); return n; } }", "function f(): number { const m: %s = q(); const n = g(m); return n; }");
		check("a/a.ts", code, """
				number ==> string
				A<X> ==> A<Y>
				Map<K, A<X>> ==> Map<K, A<Y>>
				A[] ==> A[][]
				A[] ==> A
				readonly A[] ==> A[]
				A | B ==> A | C
				A & B ==> A | B
				[A, B] ==> [A, C]
				[A, B?] ==> [A, B]
				[A, ...B[]] ==> [A, B[]]
				(a: A) => B ==> (a: A) => C
				(a: A) => B ==> new (a: A) => B
				keyof A ==> A
				typeof a ==> typeof b
				unique symbol ==> symbol
				A['x'] ==> A['y']
				'a' ==> 'b'
				1 ==> 2
				{ a: A } ==> { a: B }
				{ a?: A } ==> { a: A }
				{ readonly a: A } ==> { a: A }
				{ [k: string]: A } ==> { [k: string]: B }
				{ (x: A): B } ==> { (x: A): C }
				A extends B ? C : D ==> A extends B ? C : E
				{ [K in A]: B } ==> { [K in A]: C }
				N.A ==> N.B
				N.A<X> ==> N.A<Y>
				(A | B)[] ==> A | B[]
				`a${A}` ==> `b${A}`
				import('x').A ==> import('x').B
				A | undefined ==> A
				{ a: A } ==> { b: A }
				{ f(x: A): B } ==> { f(x: C): B }
				{ f(x: A): B } ==> { f?(x: A): B }
				{ new (x: A): B } ==> { (x: A): B }
				{ [k: string]: A } ==> { [k: number]: A }
				[x: A, y: B] ==> [x: A, y?: B]
				[x: A] ==> [A]
				(a?: A) => B ==> (a: A) => B
				(a, b) => B ==> (a) => B
				(keyof A)[] ==> keyof A[]
				(() => A) | B ==> () => A | B
				(A | B) & C ==> A | B & C
				import('x').A<B> ==> import('x').A<C>
				1 ==> '1'
				""", Map.of());
	}

	@Test
	public void cpp() throws Exception {
		Map<String, String> code = code("int f(%s m) { int n = g(m); return n; }", "%s f(int m) { int n = g(m); return h(n); }",
				"class C { %s m; int f() { int n = g(m); return n; } };", "int f() { %s m = q(); int n = g(m); return n; }");
		Map<String, List<String>> gaps = new LinkedHashMap<>();
		//the declaration is parsed as an expression, since the file does not declare the template
		gaps.put(VARIABLE, List.of("array<A, 3> ==> array<A, 4>", "function<int(A)> ==> function<int(B)>", "A<X>::B<Y> ==> A<X>::B<Z>",
				"function<void(A) const> ==> function<void(A)>", "tuple<A, B...> ==> tuple<A, B>"));
		check("a/a.cpp", code, """
				int ==> long
				vector<A> ==> vector<B>
				map<K, vector<A>> ==> map<K, vector<B>>
				A ==> A&
				A* ==> A&
				A& ==> A&&
				const A& ==> A&
				A* ==> A* const
				A** ==> A*
				std::vector<A> ==> my::vector<A>
				std::vector<A>& ==> std::vector<A>
				array<A, 3> ==> array<A, 4>
				function<int(A)> ==> function<int(B)>
				struct A ==> struct B
				unsigned int ==> int
				vector<A>::iterator ==> vector<A>::const_iterator
				volatile A* ==> A*
				A<X>::B<Y> ==> A<X>::B<Z>
				A const& ==> A&
				struct A* ==> A*
				vector<const A*> ==> vector<A*>
				map<K, vector<A>::iterator> ==> map<K, vector<B>::iterator>
				const vector<A*>* const ==> const vector<A*>*
				function<void(A) const> ==> function<void(A)>
				function<int(*)(A)> ==> function<int(*)(B)>
				unique_ptr<A[]> ==> unique_ptr<A>
				tuple<A, B...> ==> tuple<A, B>
				""", gaps);
	}

	@Test
	public void csharp() throws Exception {
		Map<String, String> code = code("class C { int F(%s m) { var n = G(m); return n; } }", "class C { %s F(int m) { var n = G(m); return H(n); } }",
				"class C { %s m; int F() { var n = G(m); return n; } }", "class C { int F() { %s m = Q(); var n = G(m); return n; } }");
		check("a/A.cs", code, """
				int ==> long
				List<A> ==> List<B>
				Dictionary<K, List<A>> ==> Dictionary<K, List<B>>
				A[] ==> A[,]
				A[] ==> A[][]
				A[] ==> A
				A? ==> A
				List<A>? ==> List<A>
				List<A?> ==> List<A>
				List<A>[] ==> List<A>[,]
				(A, B) ==> (A, C)
				(A, List<B>) ==> (A, List<C>)
				(A, List<B>) ==> (A, List<B>, C)
				(A x, B y) ==> (A x, C y)
				(List<A> x, B y) ==> (List<A> x, C y)
				(List<A>, List<B>) ==> (List<A>, List<C>)
				N.A ==> N.B
				N.A<X> ==> N.A<Y>
				A<X>.B ==> A<X>.C
				A<X>.B<Y> ==> A<X>.B<Z>
				A* ==> A
				dynamic ==> object
				delegate*<A, B> ==> delegate*<A, C>
				(A x, B y) ==> (A x, B z)
				(A, B)? ==> (A, B)
				A<X>.B[] ==> A<X>.B
				A[]? ==> A?[]
				delegate* unmanaged<ref A, B> ==> delegate* unmanaged<A, B>
				""", Map.of());
	}

	@Test
	public void python() throws Exception {
		Map<String, String> code = code("def f(m: %s, k):\n    n = g(m)\n    return n\n", "def f(m, k) -> %s:\n    n = g(m)\n    return h(n)\n",
				"class C:\n    m: %s = q()\n    def f(self):\n        n = g(self.m)\n        return n\n", "def f(k):\n    m: %s = q()\n    n = g(m)\n    return n\n");
		check("a/a.py", code, """
				int ==> str
				int ==> float
				A ==> B
				List[A] ==> List[B]
				List[A] ==> Set[A]
				Dict[K, List[A]] ==> Dict[K, List[B]]
				Optional[A] ==> A
				A | None ==> A
				A | B ==> A | C
				list[A] | B ==> list[A] | C
				list[A] | dict[K, A] ==> list[A] | dict[K, B]
				m.A ==> m.B
				'A' ==> 'B'
				Callable[[A], B] ==> Callable[[A], C]
				Callable[[A], B] ==> Callable[[C], B]
				Tuple[A, ...] ==> Tuple[A, B]
				Literal['a'] ==> Literal['b']
				Annotated[A, 1] ==> Annotated[A, 2]
				m.A[X] ==> m.A[Y]
				None ==> A
				Callable[..., A] ==> Callable[[], A]
				Generic[*A] ==> Generic[*B]
				(A | B) | C ==> A | B
				""", Map.of());
	}

	//the annotations of the Python parameters are not checked, so an argument with another type does not prevent the detection of an extracted function,
	//and a parameter of the extracted function with another type and the same name is not renamed
	@Test
	public void pythonArgumentsWithOtherTypes() throws Exception {
		String before = """
				def receive(settings: Annotated[Settings, Depends(get_settings)], stories: list[Story]):
				    url = settings.database_url
				    if url is None:
				        raise ConfigurationError("Set DATABASE_URL")
				    titles = ", ".join(clean(story.title) for story in stories)
				    save(url, titles)
				""";
		String after = """
				def receive(settings: Annotated[Settings, Depends(get_settings)], stories: list[Story]):
				    url = database_url(settings)
				    titles = titles_of(stories)
				    save(url, titles)

				def database_url(settings: Settings):
				    url = settings.database_url
				    if url is None:
				        raise ConfigurationError("Set DATABASE_URL")
				    return url

				def titles_of(stories: Sequence[Story]):
				    return ", ".join(clean(story.title) for story in stories[:MAX_STORIES])
				""";
		List<String> refactorings = model("a/a.py", before).diff(model("a/a.py", after)).getRefactorings().stream().map(r -> r.getName()).toList();
		assertEquals(2, refactorings.stream().filter(name -> name.equals("Extract Method")).count(), refactorings.toString());
		assertFalse(refactorings.contains("Rename Parameter"), refactorings.toString());
	}

	@Test
	public void rust() throws Exception {
		Map<String, String> code = code("fn f(m: %s) -> u8 { let n = g(m); n }", "fn f(m: u8) -> %s { let n = g(m); h(n) }",
				"struct C { m: %s }\nimpl C { fn f(&self) -> u8 { let n = g(self.m); n } }", "fn f() -> u8 { let m: %s = q(); let n = g(m); n }");
		check("a/src/a.rs", code, """
				u8 ==> u16
				Vec<A> ==> Vec<B>
				HashMap<K, Vec<A>> ==> HashMap<K, Vec<B>>
				&A ==> A
				&mut A ==> &A
				&'a A ==> &'b A
				[A] ==> [B]
				&[A] ==> &[A; 4]
				[A; 3] ==> [A; 4]
				&[Vec<A>] ==> &[Vec<A>; 4]
				(A, B) ==> (A, C)
				(Vec<A>, B) ==> (Vec<A>, C)
				(Vec<A>, Vec<B>) ==> (Vec<A>, Vec<C>)
				*const A ==> *mut A
				fn(A) -> B ==> fn(A) -> C
				fn(Vec<A>) -> B ==> fn(Vec<A>) -> C
				Box<dyn A> ==> Box<dyn B>
				Box<dyn A + 'a> ==> Box<dyn A>
				impl A<X> + B ==> impl A<X> + C
				dyn Fn(A) -> B ==> dyn Fn(A) -> C
				a::A ==> b::A
				&a::b::A ==> a::b::A
				<T as A>::B ==> <T as A>::C
				A<X>::B ==> A<X>::C
				! ==> A
				dyn for<'a> F<'a> ==> dyn F<'a>
				A<3> ==> A<4>
				""", Map.of());
	}

	//the source code at the location of every type inside the type of a parameter;
	//the types made from text have the location of the whole type, and may keep the space before them
	@Test
	public void locationsOfInnerTypes() throws Exception {
		assertEquals(List.of("K: K", "List<A[]>: List<A[]>", "A[]: A[]"), innerTypes("a/A.java", "class C { void f(Map<K, List<A[]>> m) { } }"));
		assertEquals(List.of("? extends O<X>.B<Y>: ? extends O<X>.B<Y>", "O<X>.B<Y>: O<X>.B<Y>", "O<X>: O<X>", "X: X", "B<Y>: B<Y>", "Y: Y"), innerTypes("a/A.java", "class C { void f(List<? extends O<X>.B<Y>> m) { } }"));
		assertEquals(List.of("K: K", "List<A>: List<A>", "A: A"), innerTypes("a/a.kt", "fun f(m: Map<K, List<A>>) { }"));
		assertEquals(List.of("out N.B<C?>.D?: out N.B<C?>.D?", "N.B<C?>: N.B<C?>", "N: N", "B<C?>: B<C?>", "C?: C?", "D: D"), innerTypes("a/a.kt", "fun f(m: List<out N.B<C?>.D?>) { }"));
		assertEquals(List.of("(suspend A.(B) -> C?)?: (suspend A.(b: B) -> C?)?", "A: A", "B: B", "C?: C?"), innerTypes("a/a.kt", "fun f(m: List<(suspend A.(b: B) -> C?)?>) { }"));
		assertEquals(List.of("K: K", "List<A>: List<A>", "A: A"), innerTypes("a/a.ts", "function f(m: Map<K, List<A>>) { }"));
		assertEquals(List.of("N.M.A<B[]>: N.M.A<B[]>", "N.M: N.M", "A<B[]>: A<B[]>", "B[]: B[]"), innerTypes("a/a.ts", "function f(m: Set<N.M.A<B[]>>) { }"));
		assertEquals(List.of("A: A", "(B|((C?) -> D))[]: (B | ((c?: C) => D))[]", "B: B", "(C?) -> D: ((c?: C) => D)", "C?: C", "D: D"), innerTypes("a/a.ts", "function f(m: { readonly a?: A, [k: string]: (B | ((c?: C) => D))[] }) { }"));
		assertEquals(List.of("K: K", "List<A>: List<A>", "A: A"), innerTypes("a/a.cpp", "void f(Map<K, List<A>> m) { }"));
		assertEquals(List.of("std.vector<const A*>: std::vector<const A*>", "const A*: const A*", "iterator: iterator"), innerTypes("a/a.cpp", "void f(std::vector<const A*>::iterator m) { }"));
		assertEquals(List.of("void(A*, int): void(A* a, int)", "A*: A", "int: int", "void: void"), innerTypes("a/a.cpp", "void f(function<void(A* a, int)> m) { }"));
		assertEquals(List.of("K: K", "List<A>: List<A>", "A: A"), innerTypes("a/A.cs", "class C { void F(Map<K, List<A>> m) { } }"));
		assertEquals(List.of("A x: A x", "A: A", "N.B<C>.D[]? y: N.B<C>.D[]? y", "N.B<C>.D[]?: N.B<C>.D[]?", "N.B<C>: N.B<C>", "C: C", "D: D"),
				innerTypes("a/A.cs", "class C { void F((A x, N.B<C>.D[]? y) m) { } }"));
		assertEquals(List.of("K: K", "List[A]: List[A]", "A: A"), innerTypes("a/a.py", "def f(m: Map[K, List[A]]):\n    pass\n"));
		assertEquals(List.of("[A,'B']: [A, 'B']", "A: A", "'B': 'B'", "C|None: (C | None)", "C: C", "None: None"), innerTypes("a/a.py", "def f(m: Callable[[A, 'B'], (C | None)]):\n    pass\n"));
		assertEquals(List.of("A: A", "*B: *B"), innerTypes("a/a.py", "def f(*m: Map[A, *B]):\n    pass\n"));
		assertEquals(List.of("K: K", "List<A>: List<A>", "A: A"), innerTypes("a/src/a.rs", "fn f(m: Map<K, List<A>>) { }"));
	}

	//the class of a creation is located at its name, and not at the whole creation
	@Test
	public void locationsOfCreatedClasses() throws Exception {
		assertEquals("m.A: m.A", createdClass("a/a.py", "def f():\n    x = m.A(1)\n"));
		assertEquals("A: A", createdClass("a/a.kt", "fun f() { val x = A<B>(1) }"));
		assertEquals("A: m.n.A", createdClass("a/a.kt", "fun f() { val x = m.n.A(1) }"));
		assertEquals("A: A", createdClass("a/a.ts", "function f() { const x = new m.A(1); }"));
	}

	private static String createdClass(String path, String source) throws Exception {
		UMLType type = ((ObjectCreation)model(path, source).getClassList().get(0).getOperations().get(0).getAllCreations().get(0)).getType();
		return type + ": " + source.substring(type.getLocationInfo().getStartOffset(), type.getLocationInfo().getEndOffset());
	}

	//a declaration without a written type is inferred in every language, also when a keyword is written in its place
	@Test
	public void inferredTypes() throws Exception {
		assertEquals(List.of("var", "Inferred"), inferredVariables("a/A.java", "class C { void f() { var x = g(); int y = 1; h(z -> z); } }"));
		assertEquals(List.of("var", "Inferred"), inferredVariables("a/A.cs", "class C { void F() { var x = G(); int y = 1; H(z => z); } }"));
		assertEquals(List.of("auto"), inferredVariables("a/a.cpp", "void f() { auto x = g(); int y = 1; }"));
		assertEquals(List.of("Inferred"), inferredVariables("a/a.kt", "fun f() { val x = g(); val y: Int = 1 }"));
		assertEquals(List.of("Inferred"), inferredVariables("a/a.ts", "function f() { const x = g(); const y: number = 1; }"));
		assertEquals(List.of("Inferred", "Inferred"), inferredVariables("a/a.py", "def f(p):\n    x = g()\n    y: int = 1\n"));
		assertEquals(List.of("Inferred"), inferredVariables("a/src/a.rs", "fn f() { let x = g(); let y: i32 = 1; }"));
		assertEquals("Inferred", model("a/a.py", "def f(p):\n    return p\n").getClassList().get(0).getOperations().get(0).getReturnParameter().getType().toString());
	}

	//a change between two inferred types is only a change of their operators
	@Test
	public void changesOfInferredTypes() throws Exception {
		assertTrue(UMLType.syntheticType("var", Constants.CSHARP).bothInferred(new InferredType()));
		assertFalse(UMLType.syntheticType("int", Constants.CSHARP).bothInferred(new InferredType()));
		List<Refactoring> refactorings = model("a/a.cpp", "void f() { auto x = g(); h(x); }").diff(model("a/a.cpp", "void f() { const auto& x = g(); h(x); }")).getRefactorings();
		assertEquals(List.of("Change Variable Type"), refactorings.stream().map(r -> r.getRefactoringType().getDisplayName()).toList());
	}

	private static List<String> inferredVariables(String path, String source) throws Exception {
		List<String> types = new ArrayList<>();
		UMLOperation operation = model(path, source).getClassList().get(0).getOperations().get(0);
		List<VariableDeclaration> variables = new ArrayList<>(operation.getAllVariableDeclarations());
		operation.getAllLambdas().forEach(lambda -> variables.addAll(lambda.getParameters()));
		for(VariableDeclaration variable : new java.util.LinkedHashSet<>(variables)) {
			if(variable.getType().isInferred()) {
				types.add(variable.getType().toString());
			}
		}
		return types;
	}

	//the function returns a boolean or nothing, and not the checked type
	@Test
	public void typePredicates() throws Exception {
		assertEquals(List.of("Change Return Type boolean to x is A"), changedReturnTypes("boolean", "x is A"));
		assertEquals(List.of("Change Return Type A to x is A"), changedReturnTypes("A", "x is A"));
		assertEquals(List.of("Change Return Type x is A to x is B[]"), changedReturnTypes("x is A", "x is B[]"));
		assertEquals(List.of("Change Return Type x is A to asserts x is A"), changedReturnTypes("x is A", "asserts x is A"));
		assertEquals(List.of("Change Return Type void to asserts x"), changedReturnTypes("void", "asserts x"));
		assertEquals(List.of("Change Return Type this is A to this is B"), changedReturnTypes("this is A", "this is B"));
		assertEquals(List.of(), changedReturnTypes("x is A", "x is A"));
		assertEquals(List.of("(any) -> x is A: (x: any) => x is A", "any: any", "x is A: x is A", "A: A"), innerTypes("a/a.ts", "function f(m: Set<(x: any) => x is A>) { }"));
	}

	private static List<String> changedReturnTypes(String before, String after) throws Exception {
		String code = "class C { f(x: any): %s { return g(x); } }";
		return model("a/a.ts", code.formatted(before)).diff(model("a/a.ts", code.formatted(after))).getRefactorings().stream()
				.map(r -> r.toString().replace("\t", " ")).map(s -> s.substring(0, s.indexOf(" in method"))).toList();
	}

	@Test
	public void syntheticTypes() {
		UMLType type = UMLType.syntheticType("Map<K,Map<A,List<B>>>[][]", Constants.JAVA);
		assertEquals("Map<K,Map<A,List<B>>>[][]", type.toString());
		assertEquals(List.of("K", "Map<A,List<B>>"), type.getTypeArguments().stream().map(UMLType::toString).toList());
		assertEquals(List.of("(A) -> B"), UMLType.syntheticType("List<(A) -> B>", Constants.KOTLIN).getTypeArguments().stream().map(UMLType::toString).toList());
		assertEquals("A<B>.C<D<E>>", UMLType.syntheticType("A<B>.C<D<E>>", Constants.JAVA).toString());
	}

	//an operator that is not part of equality does not separate two types, but it is a change of the type
	@Test
	public void operators() {
		TypeOperator nullable = new TypeOperator(TypeOperator.Kind.NULLABLE, "?", null);
		UMLType type = UMLType.syntheticType("List<A>", Constants.KOTLIN);
		UMLType outer = UMLType.syntheticType("List<A>", Constants.KOTLIN);
		outer.applyOperator(nullable);
		UMLType inner = UMLType.syntheticType("List<A>", Constants.KOTLIN);
		inner.getTypeArguments().get(0).applyOperator(nullable);
		for(UMLType other : List.of(outer, inner)) {
			assertEquals(type, other);
			assertEquals(type.hashCode(), other.hashCode());
			assertTrue(type.equalsQualified(other));
			assertFalse(type.unchanged(other));
			assertTrue(other.unchanged(other));
		}
		assertFalse(outer.unchanged(inner));
		//the Java type corresponds to both
		assertTrue(UMLType.syntheticType("List<A>", Constants.JAVA).unchanged(outer));

		//the operators keep their order, from the outermost to the innermost one, i.e., A?[] is not A[]?
		UMLType array = UMLType.syntheticType("A[][]", Constants.CSHARP);
		assertEquals(2, array.getArrayDimension());
		assertEquals("A[][]", array.toString());
		array.applyOperator(nullable);
		assertEquals(List.of(TypeOperator.Kind.NULLABLE, TypeOperator.Kind.ARRAY, TypeOperator.Kind.ARRAY), array.getOperators().stream().map(TypeOperator::kind).toList());
		//a clone does not share the operators applied after it was created
		LeafType clone = ((LeafType)array).cloneAsQualified();
		clone.setVarargs();
		assertEquals(3, clone.getArrayDimension());
		assertEquals(2, array.getArrayDimension());
	}

	//the operators that are not part of equality do not separate two methods or two languages
	@Test
	public void operatorsNotPartOfEquality() throws Exception {
		assertEquals("List<A>.f", model("a/a.kt", "fun List<A>?.f() { }").getClassList().get(0).getOperations().get(0).getName());
		UMLType kotlin = model("a/a.kt", "fun f(m: (suspend N.B<in C?>?.(D?) -> E?)?) { }").getClassList().get(0).getOperations().get(0).getParametersWithoutReturnType().get(0).getType();
		assertEquals("(suspend N.B<in C?>?.(D?) -> E?)?", kotlin.toString());
		UMLType nullable = model("a/a.kt", "fun f(m: List<A?>?) { }").getClassList().get(0).getOperations().get(0).getParametersWithoutReturnType().get(0).getType();
		assertTrue(UMLType.syntheticType("List<A>", Constants.JAVA).equalText(nullable));
		assertFalse(UMLType.syntheticType("List<A>", Constants.JAVA).equalText(UMLType.syntheticType("List<B>", Constants.KOTLIN)));
		assertFalse(UMLType.syntheticType("int", Constants.JAVA).equalText(UMLType.syntheticType("Int", Constants.KOTLIN)));
		assertFalse(UMLType.syntheticType("List<A>", Constants.KOTLIN).equalText(nullable));
	}

	//a change in a member of an annotated object pattern is reported only for the variable of the member
	@Test
	public void destructuredMembers() throws Exception {
		assertEquals(List.of("b"), changedParameters("{ a, b }: { a: A, b: B }", "{ a, b }: { a: A, b?: B }"));
		assertEquals(List.of("b"), changedParameters("{ a, b }: { a: A, b: B[] }", "{ a, b }: { a: A, b: C[] }"));
		assertEquals(List.of(), changedParameters("{ a, b }: { a: A, b: B }", "{ a, c }: { a: A, c: B }"));
		assertEquals(List.of("d"), changedParameters("{ a, 'b': d }: { a: A, 'b': B }", "{ a, 'b': d }: { a: A, 'b': C }"));
		assertEquals(List.of("b"), changedParameters("{ a, b }: { a: A, b: B } & P", "{ a, b }: { a: A, b?: B } & P"));
		assertEquals(List.of("b"), changedParameters("{ a, b }: { a: A } & P", "{ a, b }: { a: A } & Q"));
		assertEquals(List.of("a", "b"), changedParameters("{ a, b }: P", "{ a, b }: Q"));
	}

	private static List<String> changedParameters(String before, String after) throws Exception {
		String code = "function f(%s) { const n = g(a); h(n); return n; }";
		return model("a/a.ts", code.formatted(before)).diff(model("a/a.ts", code.formatted(after))).getRefactorings().stream()
				.filter(r -> r.getName().equals(PARAMETER)).map(r -> ((ChangeVariableTypeRefactoring)r).getOriginalVariable().getVariableName()).sorted().toList();
	}

	private static List<String> innerTypes(String file, String source) throws Exception {
		List<String> result = new ArrayList<>();
		for(UMLClass umlClass : model(file, source).getClassList()) {
			for(UMLOperation operation : umlClass.getOperations()) {
				for(UMLParameter parameter : operation.getParametersWithoutReturnType()) {
					innerTypes(parameter.getType(), source, result);
				}
			}
		}
		return result;
	}

	private static void innerTypes(UMLType type, String source, List<String> result) {
		for(UMLType component : type.components()) {
			LocationInfo location = component.getLocationInfo();
			result.add(component + ": " + (location == null ? "none" : source.substring(location.getStartOffset(), location.getEndOffset())));
			innerTypes(component, source, result);
		}
	}

	private static Map<String, String> code(String parameter, String returnType, String field, String variable) {
		Map<String, String> code = new LinkedHashMap<>();
		code.put(PARAMETER, parameter);
		code.put(RETURN, returnType);
		code.put(FIELD, field);
		code.put(VARIABLE, variable);
		return code;
	}

	private static Map<String, List<String>> everywhere(String... gaps) {
		Map<String, List<String>> map = new LinkedHashMap<>();
		for(String refactoring : List.of(PARAMETER, RETURN, FIELD, VARIABLE)) {
			map.put(refactoring, List.of(gaps));
		}
		return map;
	}

	//every line of the changes is a type before and after the change
	private static void check(String file, Map<String, String> code, String changes, Map<String, List<String>> gaps) throws Exception {
		for(String refactoring : code.keySet()) {
			Set<String> notReported = new TreeSet<>();
			for(String change : changes.lines().toList()) {
				String[] types = change.split(" ==> ");
				UMLModel before = model(file, code.get(refactoring).replace("%s", types[0]));
				UMLModel after = model(file, code.get(refactoring).replace("%s", types[1]));
				if(before.diff(after).getRefactorings().stream().noneMatch(r -> r.getName().equals(refactoring))) {
					notReported.add(change);
				}
			}
			assertEquals(new TreeSet<>(gaps.getOrDefault(refactoring, List.of())), notReported, file + ": changes not reported as " + refactoring);
		}
	}

	private static UMLModel model(String file, String source) throws Exception {
		return new UMLModelASTReader(Map.of(file, source), Set.of(), false).getUmlModel();
	}
}
