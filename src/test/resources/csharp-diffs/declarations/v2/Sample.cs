#pragma warning disable CA1062 // Validate arguments
using System;
using System.Collections.Generic;

namespace Demo.Providers
{
    /// <summary>
    /// A sample provider.
    /// </summary>
    [Serializable]
    [Obsolete("old")]
    public sealed class SampleProvider : IProvider, IDisposable
    {
        /// <summary>
        /// The items.
        /// </summary>
        private readonly List<object> _items = new();

        /// <summary>
        /// Initializes a new instance of the <see cref="SampleProvider"/> class.
        /// </summary>
        /// <param name="name">The name.</param>
        public SampleProvider(string name) : base()
        {
            Name = name;
        }

        /// <inheritdoc />
        public string Name { get; set; }

        /// <inheritdoc />
        public string Key => "sample";

        [HttpGet("items/{id}")]
        public async Task<int> CountAsync(long id, params string[] names)
        {
            int count = 0;
            if (id > 0)
            {
                count++;
            }
            else
            {
                count--;
            }

            foreach (var item in _items)
            {
                count += item.Length + 1;
            }

            for (int i = 0; i < names.Length; i++)
            {
                count += names[i].Length;
            }

            while (count > 100)
            {
                count /= 2;
            }

            switch (id)
            {
                case 1:
                    count = 1;
                    break;
                default:
                    break;
            }

            try
            {
                await Task.Delay(1);
            }
            catch (InvalidOperationException ex)
            {
                Console.WriteLine(ex);
            }
            finally
            {
                count = 0;
            }

            using (var stream = Open())
            {
                count++;
            }

            lock (_items)
            {
                count++;
            }

            return count;
        }

        public static int Twice(int x) => x * 2;

        public Task StopAsync()
        {
            return Task.CompletedTask;
        }

        public void Dispose()
        {
        }
    }
}
