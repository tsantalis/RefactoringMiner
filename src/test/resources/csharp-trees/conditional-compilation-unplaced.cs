class C : A
#if X
    , IB // b
#endif
{
    int M(int a)
    {
        var t =
#if Y
            F(a);
#else
            G(a);
#endif
        switch (a)
        {
            case 1:
#if Z
                if (a is int b)
                {
#else
                int b = a;
#endif
                    return b;
#if Z
                }
#endif
                break;
        }
        return t;
    }
}
