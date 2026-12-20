package com.shanbase.adminutilz.api.integration;

import java.util.UUID;

public interface RankProvider {
    boolean available();

    int weight(UUID player);

    String group(UUID player);

    default boolean setTemporaryGroup(UUID player, String group) {
        return false;
    }

    default void clearTemporaryGroups(UUID player) {
    }
}
