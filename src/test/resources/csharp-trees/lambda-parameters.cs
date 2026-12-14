class C
{
    void M()
    {
        F((ref int a, ref int b) => 1);
        F((int a, ref int b) => 1);
        F((out int b) => 1);
        F((in int c) => 1);
        F((ref readonly int d) => 1);
        F((scoped ref int e) => 1);
        F((params int[] f) => 1);
        F(([A] ref int g) => 1);
    }

    void N(ref int h, ref readonly int i, params int[] j) { }
}
