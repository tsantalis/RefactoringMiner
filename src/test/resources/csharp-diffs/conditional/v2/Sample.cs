namespace Shop.Conditional
{
    public class Sample
    {
#if NET20
        public int Scale(int x)
        {
            var y = x * 2 + 1;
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
            Log("kind", value, 1);
#endif
            if (value is int)
            {
                return "int";
            }
#if HAVE_BIG_INTEGER
            else if (value is long)
            {
                return "long" + 1;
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
            Assert(Scale(x) > x);
        }
    }
}
