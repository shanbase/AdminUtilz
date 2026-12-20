package com.shanbase.adminutilz.modules.combat;

import com.shanbase.adminutilz.api.integration.CombatTagQuery;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class CombatTagManager implements CombatTagQuery {
    private final Map<UUID, Long> tags = new ConcurrentHashMap<>();
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();

    public void tag(UUID uuid, long durationMillis) {
        long ends = System.currentTimeMillis() + durationMillis;
        tags.merge(uuid, ends, Math::max);
    }

    public void untag(UUID uuid) {
        tags.remove(uuid);
    }

    @Override
    public boolean isTagged(UUID uuid) {
        Long ends = tags.get(uuid);
        if (ends == null) {
            return false;
        }
        if (System.currentTimeMillis() > ends) {
            tags.remove(uuid, ends);
            return false;
        }
        return true;
    }

    @Override
    public long tagEndsAt(UUID uuid) {
        Long ends = tags.get(uuid);
        if (ends == null || System.currentTimeMillis() > ends) {
            return 0;
        }
        return ends;
    }

    public long remainingMillis(UUID uuid) {
        long ends = tagEndsAt(uuid);
        return ends == 0 ? 0 : ends - System.currentTimeMillis();
    }

    public int taggedCount() {
        int count = 0;
        for (UUID uuid : tags.keySet()) {
            if (isTagged(uuid)) {
                count++;
            }
        }
        return count;
    }

    public List<UUID> taggedPlayers() {
        List<UUID> out = new ArrayList<>();
        for (UUID uuid : tags.keySet()) {
            if (isTagged(uuid)) {
                out.add(uuid);
            }
        }
        return out;
    }

    public void startCooldown(UUID uuid, long durationMillis) {
        cooldowns.put(uuid, System.currentTimeMillis() + durationMillis);
    }

    public boolean inCooldown(UUID uuid) {
        Long ends = cooldowns.get(uuid);
        if (ends == null) {
            return false;
        }
        if (System.currentTimeMillis() > ends) {
            cooldowns.remove(uuid, ends);
            return false;
        }
        return true;
    }

    public long cooldownRemainingMillis(UUID uuid) {
        Long ends = cooldowns.get(uuid);
        if (ends == null || System.currentTimeMillis() > ends) {
            return 0;
        }
        return ends - System.currentTimeMillis();
    }

    public void clear(UUID uuid) {
        tags.remove(uuid);
        cooldowns.remove(uuid);
    }
}
