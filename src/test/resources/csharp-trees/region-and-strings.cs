#region R
using System;
namespace N
{
    /// doc
    public class C<T> : B, I where T : class
    {
        #if DEBUG
        int x = 1;
        #else
        int x = 2;
        #endif
        public int P { get; set; } = 3;
        void F(ref int a, params int[] b)
        {
            var s = "a\n" + @"b" + $"c{a,3:N}" + 'd';
            object o = null; bool t = true; this.x = base.Y;
            a?.B?[0]?.C(); x++; !t; int[] arr = new int[] { 1 };
        }
    }
}
#endregion
