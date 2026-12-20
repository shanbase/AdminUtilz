package com.shanbase.adminutilz.api.util;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RateLimiterTest {

    @Test
    void allowsUpToCapacity() {
        RateLimiter limiter = new RateLimiter();
        assertTrue(limiter.tryAcquire("k", 3, 0));
        assertTrue(limiter.tryAcquire("k", 3, 0));
        assertTrue(limiter.tryAcquire("k", 3, 0));
        assertFalse(limiter.tryAcquire("k", 3, 0));
    }

    @Test
    void keysAreIndependent() {
        RateLimiter limiter = new RateLimiter();
        assertTrue(limiter.tryAcquire("a", 1, 0));
        assertFalse(limiter.tryAcquire("a", 1, 0));
        assertTrue(limiter.tryAcquire("b", 1, 0));
    }

    @Test
    void resetRestoresCapacity() {
        RateLimiter limiter = new RateLimiter();
        assertTrue(limiter.tryAcquire("k", 1, 0));
        assertFalse(limiter.tryAcquire("k", 1, 0));
        limiter.reset("k");
        assertTrue(limiter.tryAcquire("k", 1, 0));
    }
}
