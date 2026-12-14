#nullable enable

#pragma warning disable CS1591 // docs
using System;
#if NET
using System.Buffers;
#endif

namespace N
{
#if DEBUG
    [Obsolete]
#endif
    public class C
    {
        #region Fields
        private int _a;
        #endregion

#if NET6_0_OR_GREATER && !NETSTANDARD2_0
        public void M() { }
#elif NET5
        public void M(int x) { }
#else
        public void M(string s) { }
#endif

        void F(object value)
        {
            if (value is int i)
            {
                G(i);
            }
#if HAVE_LONG
            else if (value is long l)
            {
                G(l);
            }
#endif
            else
            {
#if !NET
                G(0);
#else
                G(1);
#endif // !NET
            }
        }
    }
}
