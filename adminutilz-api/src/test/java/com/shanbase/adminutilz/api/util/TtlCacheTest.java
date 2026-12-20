package com.shanbase.adminutilz.api.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class TtlCacheTest {

    @Test
    void returnsValueBeforeExpiry() {
        TtlCache<String, String> cache = new TtlCache<>(60_000);
        cache.put("a", "1");
        assertEquals("1", cache.get("a"));
    }

    @Test
    void expiresAfterTtl() throws InterruptedException {
        TtlCache<String, String> cache = new TtlCache<>(30);
        cache.put("a", "1");
        Thread.sleep(60);
        assertNull(cache.get("a"));
        assertEquals(0, cache.size());
    }

    @Test
    void perEntryTtlOverridesDefault() throws InterruptedException {
        TtlCache<String, String> cache = new TtlCache<>(60_000);
        cache.put("short", "x", 20);
        cache.put("long", "y", 60_000);
        Thread.sleep(50);
        assertNull(cache.get("short"));
        assertEquals("y", cache.get("long"));
    }

    @Test
    void invalidateAndClear() {
        TtlCache<String, String> cache = new TtlCache<>(60_000);
        cache.put("a", "1");
        cache.put("b", "2");
        cache.invalidate("a");
        assertNull(cache.get("a"));
        cache.clear();
        assertEquals(0, cache.size());
    }
}
