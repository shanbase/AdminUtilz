package com.shanbase.adminutilz.api.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.inventory.ItemStack;

public record ProfileData(List<ItemStack> inventory, List<ItemStack> enderChest,
                          int experienceLevel, float experienceProgress, int totalExperience,
                          double health, double maxHealth) {

    public static ProfileData empty() {
        return new ProfileData(List.of(), List.of(), 0, 0f, 0, 20.0, 20.0);
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("inventory", serializeItems(inventory));
        map.put("ender-chest", serializeItems(enderChest));
        map.put("exp-level", experienceLevel);
        map.put("exp-progress", (double) experienceProgress);
        map.put("total-exp", totalExperience);
        map.put("health", health);
        map.put("max-health", maxHealth);
        return map;
    }

    public static ProfileData fromMap(Map<?, ?> map) {
        if (map == null) {
            return empty();
        }
        return new ProfileData(
                deserializeItems(map.get("inventory")),
                deserializeItems(map.get("ender-chest")),
                (int) dbl(map.get("exp-level")),
                (float) dbl(map.get("exp-progress")),
                (int) dbl(map.get("total-exp")),
                dblOr(map.get("health"), 20.0),
                dblOr(map.get("max-health"), 20.0));
    }

    public static List<Map<String, Object>> serializeItems(List<ItemStack> items) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (items == null) {
            return out;
        }
        for (ItemStack item : items) {
            if (item == null || item.getType().isAir()) {
                out.add(new LinkedHashMap<>());
            } else {
                out.add(item.serialize());
            }
        }
        return out;
    }

    public static List<ItemStack> deserializeItems(Object raw) {
        List<ItemStack> out = new ArrayList<>();
        if (!(raw instanceof List<?> list)) {
            return out;
        }
        for (Object element : list) {
            ItemStack item = null;
            if (element instanceof ItemStack stack) {
                item = stack;
            } else if (element instanceof Map<?, ?> map) {
                try {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> typed = (Map<String, Object>) map;
                    item = ItemStack.deserialize(typed);
                } catch (Exception ignored) {
                }
            }
            if (item != null && item.getType().isAir()) {
                item = null;
            }
            out.add(item);
        }
        return out;
    }

    private static double dbl(Object value) {
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        if (value == null) {
            return 0.0;
        }
        try {
            return Double.parseDouble(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    private static double dblOr(Object value, double fallback) {
        return value == null ? fallback : dbl(value);
    }
}
