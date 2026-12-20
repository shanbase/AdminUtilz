package com.shanbase.adminutilz.api.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.inventory.ItemStack;

public record GraveRecord(UUID id, UUID ownerUuid, String ownerName, String world,
                          double x, double y, double z, float yaw, float pitch,
                          List<ItemStack> items, int experience, long createdAt,
                          long protectedUntil, boolean claimed) {

    public boolean isProtected(long now) {
        return now < protectedUntil && !claimed;
    }

    public boolean expired(long now, long despawnMillis) {
        return now - createdAt > despawnMillis;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id.toString());
        map.put("owner-uuid", ownerUuid.toString());
        map.put("owner-name", ownerName);
        map.put("world", world);
        map.put("x", x);
        map.put("y", y);
        map.put("z", z);
        map.put("yaw", (double) yaw);
        map.put("pitch", (double) pitch);
        map.put("items", ProfileData.serializeItems(items));
        map.put("experience", experience);
        map.put("created-at", createdAt);
        map.put("protected-until", protectedUntil);
        map.put("claimed", claimed);
        return map;
    }

    public static GraveRecord fromMap(Map<?, ?> map) {
        if (map == null) {
            return null;
        }
        return new GraveRecord(
                UUID.fromString(String.valueOf(map.get("id"))),
                UUID.fromString(String.valueOf(map.get("owner-uuid"))),
                str(map.get("owner-name")),
                str(map.get("world")),
                dbl(map.get("x")), dbl(map.get("y")), dbl(map.get("z")),
                (float) dbl(map.get("yaw")), (float) dbl(map.get("pitch")),
                ProfileData.deserializeItems(map.get("items")),
                (int) dbl(map.get("experience")),
                lng(map.get("created-at")),
                lng(map.get("protected-until")),
                bool(map.get("claimed")));
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static boolean bool(Object value) {
        if (value instanceof Boolean b) {
            return b;
        }
        return value != null && Boolean.parseBoolean(String.valueOf(value));
    }

    private static double dbl(Object value) {
        return value instanceof Number n ? n.doubleValue() : 0.0;
    }

    private static long lng(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }
}
