package com.shanbase.adminutilz.modules.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class CombatTagManagerTest {

    private final CombatTagManager tags = new CombatTagManager();

    @Test
    void tagStateMachine() {
        UUID uuid = UUID.randomUUID();
        assertFalse(tags.isTagged(uuid));
        tags.tag(uuid, 60_000);
        assertTrue(tags.isTagged(uuid));
        assertTrue(tags.remainingMillis(uuid) > 0);
        tags.untag(uuid);
        assertFalse(tags.isTagged(uuid));
    }

    @Test
    void tagExtendsNotShrinks() {
        UUID uuid = UUID.randomUUID();
        tags.tag(uuid, 60_000);
        long first = tags.tagEndsAt(uuid);
        tags.tag(uuid, 1_000);
        assertEquals(first, tags.tagEndsAt(uuid));
    }

    @Test
    void expiryIsLazy() throws InterruptedException {
        UUID uuid = UUID.randomUUID();
        tags.tag(uuid, 20);
        assertTrue(tags.isTagged(uuid));
        Thread.sleep(50);
        assertFalse(tags.isTagged(uuid));
        assertTrue(tags.taggedPlayers().isEmpty());
    }

    @Test
    void cooldownLifecycle() {
        UUID uuid = UUID.randomUUID();
        assertFalse(tags.inCooldown(uuid));
        tags.startCooldown(uuid, 60_000);
        assertTrue(tags.inCooldown(uuid));
        assertTrue(tags.cooldownRemainingMillis(uuid) > 0);
        tags.clear(uuid);
        assertFalse(tags.inCooldown(uuid));
    }

    @Test
    void taggedCount() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        tags.tag(a, 60_000);
        tags.tag(b, 60_000);
        assertEquals(2, tags.taggedCount());
        assertEquals(2, tags.taggedPlayers().size());
    }
}
