package com.shanbase.adminutilz.api;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;

public interface PacketBridge {
    PacketBridge NOOP = new PacketBridge() {
        @Override
        public boolean isActive() {
            return false;
        }
    };

    boolean isActive();

    default void hideFromTab(UUID playerUuid) {
    }

    default void showInTab(UUID playerUuid) {
    }

    default void hidePosition(Player viewer, Player target) {
    }

    default void showPosition(Player viewer, Player target) {
    }

    default void clearHiddenFor(Player viewer) {
    }

    default void setFakeHealth(Player player, double health) {
    }

    default void clearFakeHealth(Player player) {
    }

    default boolean isSoundSuppressed(Player player, String soundKey) {
        return false;
    }

    default void suppressSound(Player player, String soundKey) {
    }

    default void unsuppressSound(Player player, String soundKey) {
    }

    class HiddenTracker {
        private final Set<String> hiddenPairs = ConcurrentHashMap.newKeySet();
        private final Set<UUID> hiddenFromTab = ConcurrentHashMap.newKeySet();

        public boolean isHidden(UUID viewer, UUID target) {
            return hiddenPairs.contains(viewer + ":" + target);
        }

        public void hide(UUID viewer, UUID target) {
            hiddenPairs.add(viewer + ":" + target);
        }

        public void show(UUID viewer, UUID target) {
            hiddenPairs.remove(viewer + ":" + target);
        }

        public void clearFor(UUID viewer) {
            hiddenPairs.removeIf(key -> key.startsWith(viewer + ":"));
        }

        public void hideTab(UUID uuid) {
            hiddenFromTab.add(uuid);
        }

        public void showTab(UUID uuid) {
            hiddenFromTab.remove(uuid);
        }

        public boolean isHiddenFromTab(UUID uuid) {
            return hiddenFromTab.contains(uuid);
        }
    }
}
