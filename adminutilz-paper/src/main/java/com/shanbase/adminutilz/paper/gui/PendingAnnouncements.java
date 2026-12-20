package com.shanbase.adminutilz.paper.gui;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

public final class PendingAnnouncements {
    public record Draft(Component component, Set<String> modes, int ticks, Sound sound,
            Consumer<Player> rewrite, long createdAt) {
    }

    private static final Map<UUID, Draft> PENDING = new ConcurrentHashMap<>();
    private static final long TTL_MILLIS = 5 * 60_000L;

    private PendingAnnouncements() {
    }

    public static void put(UUID uuid, Draft draft) {
        PENDING.put(uuid, draft);
    }

    public static Draft poll(UUID uuid) {
        Draft draft = PENDING.remove(uuid);
        if (draft != null && System.currentTimeMillis() - draft.createdAt() > TTL_MILLIS) {
            return null;
        }
        return draft;
    }

    public static void clear(UUID uuid) {
        PENDING.remove(uuid);
    }
}
