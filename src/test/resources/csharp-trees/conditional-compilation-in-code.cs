class C
{
    void M()
    {
        if (a) { F(); }
#if X
        else { G(); }
#endif
        if (b) { F(); }
        else if (c) { G(); }
#if Y
        else
        {
            H();
        }
#else
        else { I(); }
#endif
        var o = new O
        {
            A = 1,
#if !(X || Y) || Z
            B = true,
#endif
            C = 2
        };
    }

#if !X

#endif

    [Test]
    public void T() { }
}
