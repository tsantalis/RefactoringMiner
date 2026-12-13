package org.refactoringminer.util;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A cache of the results of a pure function of strings, bounded by the number of its entries and by the characters of the strings they hold,
 * since an entry holds its strings, and the strings of a statement nesting thousands of object literals are as long as the statement,
 * i.e., 100,000 entries of the texts before the 5,000 object literals of a test fixture exceed any heap (babel 0abd34f7 test/acorn/tests-flow.js).
 * A full cache is replaced, not cleared, since clearing visits every bin of the table, i.e., a quarter of the time of OpenTripPlanner 2206c054 (issue #622).
 * Replacing the cache only discards computed results, so it does not change any result.
 */
public class BoundedCache<K, V> {
	private static final int MAX_ENTRIES = 100000;
	//a sixteenth of the heap in bytes, a character taking up to two bytes
	private static final long MAX_CHARACTERS = Runtime.getRuntime().maxMemory() / 32;
	private volatile Map<K, V> map = new ConcurrentHashMap<>();
	private final AtomicLong characters = new AtomicLong();

	public V get(K key) {
		return map.get(key);
	}

	//the characters are those of the strings the key and the value hold
	public void put(K key, V value, long keyAndValueCharacters) {
		Map<K, V> current = map;
		if(current.size() >= MAX_ENTRIES || characters.addAndGet(keyAndValueCharacters) > MAX_CHARACTERS) {
			current = new ConcurrentHashMap<>();
			map = current;
			characters.set(keyAndValueCharacters);
		}
		current.put(key, value);
	}

	public V merge(K key, V value, java.util.function.BiFunction<? super V, ? super V, ? extends V> remapping, long keyAndValueCharacters) {
		Map<K, V> current = map;
		if(current.size() >= MAX_ENTRIES || characters.addAndGet(keyAndValueCharacters) > MAX_CHARACTERS) {
			current = new ConcurrentHashMap<>();
			map = current;
			characters.set(keyAndValueCharacters);
		}
		return current.merge(key, value, remapping);
	}
}
