package org.refactoringminer.astDiff.utils;

import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Values computed from objects, kept while the objects are reachable and found by the identity of the object, for keys
 * whose equality is costly: a file content is held as one string by the graph reading it, and a WeakHashMap compares
 * every other string of that content (another graph of the same files) with the kept one in full on each lookup. A value
 * must not reference its key, or the key is never let go. Safe for concurrent use; a value may be computed twice when two
 * threads ask for it at once.
 */
public final class IdentityWeakCache<K, V> {
  private final Map<Object, V> values = new ConcurrentHashMap<>();
  private final ReferenceQueue<K> released = new ReferenceQueue<>();

  public V get(K key, Function<? super K, ? extends V> compute) {
    expunge();
    V value = values.get(new Lookup(key));
    if (value == null) {
      value = compute.apply(key);
      V kept = values.putIfAbsent(new Kept<>(key, released), value);
      if (kept != null) {
        value = kept;
      }
    }
    return value;
  }

  private void expunge() {
    for (Object key; (key = released.poll()) != null; ) {
      values.remove(key);
    }
  }

  private static Object referent(Object key) {
    return key instanceof Kept<?> kept ? kept.get() : ((Lookup) key).key;
  }

  private static boolean sameKey(Object key, Object other) {
    if (key == other) {
      return true;
    }
    if (!(other instanceof Kept<?>) && !(other instanceof Lookup)) {
      return false;
    }
    Object referent = referent(key);
    return referent != null && referent == referent(other);
  }

  // The key an entry is kept by, let go with its object
  private static final class Kept<K> extends WeakReference<K> {
    private final int hash;

    Kept(K key, ReferenceQueue<K> queue) {
      super(key, queue);
      hash = System.identityHashCode(key);
    }

    @Override
    public int hashCode() {
      return hash;
    }

    @Override
    public boolean equals(Object other) {
      return sameKey(this, other);
    }
  }

  // The key an object is looked up by, holding it only for the lookup
  private static final class Lookup {
    private final Object key;

    Lookup(Object key) {
      this.key = key;
    }

    @Override
    public int hashCode() {
      return System.identityHashCode(key);
    }

    @Override
    public boolean equals(Object other) {
      return sameKey(this, other);
    }
  }
}
