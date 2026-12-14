using A = B.C<int>;
using static System.Math;
global using X;
namespace N.M;
[Serializable, Obsolete("x")]
public sealed partial class C<in T> : List<T>.Enumerator, global::I
{
    public C(int a) : base(a) { }
    ~C() { }
    public static C operator +(C a, C b) => a;
    public static implicit operator int(C c) => 0;
    public int this[int i] { get => i; private set { } }
    public event EventHandler E;
    public event EventHandler F { add { } remove { } }
    public delegate void D(int? x, (int a, string b) t);
    private const int K = 1, L = 2;
    protected internal abstract T? M<U>(U u) where U : struct;
    int[,] a; int* p; List<int>[] l; System.Collections.Generic.List<string> q;
    void G()
    {
        if (a) return; else if (b) { } else throw new E();
        for (int i = 0, j = 1; i < 10; i++, j--) continue;
        foreach (int x in xs) ;
        while (true) break;
        do { } while (x);
        try { } catch (IOException e) when (e != null) { } catch { } finally { }
        using (var r = new R()) { }
        using var s = t;
        lock (o) { }
        checked { }
        yield return 1; yield break;
        goto L1; L1: ;
        int Local(int z) { return z; }
        Func<int, int> f = async (int y) => { await t; return y; };
        var tt = typeof(int); var dd = default(int); var d2 = default; var nn = nameof(x);
        var c1 = (int)x; var c2 = x as string; var c3 = a ? b : c; var c4 = a ?? b; x ??= y;
        var c5 = new[] { 1 }; var c6 = new { A = 1, B }; var c7 = a[1..^2]; var c8 = x!;
        var c9 = $@"a{b}"; var r2 = """raw"""; var c10 = obj.M<int>(1); var c11 = sizeof(int);
        var c12 = A.B.C; var c13 = new List<int>(); var c14 = [1, ..x]; var c15 = x with { A = 1 };
    }
}
public record R(int A) : B(A);
public record struct S;
public interface I { int P { get; } void M(); }
public enum E : byte { A = 1, B, }
public struct T { }
