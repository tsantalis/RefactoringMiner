
  // lead
#nullable enable
#pragma warning disable CS1591, 1234
[assembly: A(X = 1, Y: 2)]
class C where T : notnull, new() {
  void F() {
    switch (x) { case 1: case int n when n > 0: f(); break; default: ; break; }
    var b = o is string; var c = o is string s; var d = a?.b.c; var e = (a, b) => a; var g = x => x;
    var h = new P { A = 1, [2] = 3, L = { 4 } }; var i = from q in w where q > 1 select q;
    var j = o is { X: 0, Y.Z: 1 } p; var k = x switch { 1 => 2, _ => 3 }; F(out var z, out _);
    (var u, int v) = t; var w2 = (1, n: 2); foreach (var (a1, b1) in m) {} var y = x is not null and > 3;
  }
}
