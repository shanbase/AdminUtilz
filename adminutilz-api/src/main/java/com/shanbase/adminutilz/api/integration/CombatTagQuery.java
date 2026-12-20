package com.shanbase.adminutilz.api.integration;

import java.util.UUID;

public interface CombatTagQuery {
    boolean isTagged(UUID uuid);

    long tagEndsAt(UUID uuid);
}
