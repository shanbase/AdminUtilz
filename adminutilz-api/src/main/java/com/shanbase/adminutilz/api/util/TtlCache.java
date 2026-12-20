package com.shanbase.adminutilz.api.util;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class TtlCache<K, V> {
    private final long ttlMillis;
    private final Map<K, Entry<V>> map = new ConcurrentHashMap<>();

    public TtlCache(long ttlMillis) {
        this.ttlMillis = ttlMillis;
    }

    public V get(K key) {
        Entry<V> entry = map.get(key);
        if (entry == null) {
            return null;
        }
        if (System.currentTimeMillis() > entry.expiresAt) {
            map.remove(key, entry);
            return null;
        }
        return entry.value;
    }

    public void put(K key, V value) {
        put(key, value, ttlMillis);
    }

    public void put(K key, V value, long ttl) {
        map.put(key, new Entry<>(value, System.currentTimeMillis() + ttl));
    }

    public void invalidate(K key) {
        map.remove(key);
    }

    public void clear() {
        map.clear();
    }

    public int size() {
        purge();
        return map.size();
    }

    public void purge() {
        long now = System.currentTimeMillis();
        Iterator<Entry<V>> it = map.values().iterator();
        while (it.hasNext()) {
            if (it.next().expiresAt <= now) {
                it.remove();
            }
        }
    }

    private record Entry<V>(V value, long expiresAt) {
    }
}
