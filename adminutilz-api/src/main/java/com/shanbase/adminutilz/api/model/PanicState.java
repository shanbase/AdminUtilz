package com.shanbase.adminutilz.api.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record PanicState(boolean active, String activatedBy, long activatedAt,
                         boolean blockJoins, boolean blockChat, boolean blockCommands,
                         boolean blockInteractions, String title, String subtitle,
                         String broadcast, String kickMessage, List<String> commands) {

    public static PanicState inactive() {
        return new PanicState(false, null, 0, false, false, false, false,
                null, null, null, null, List.of());
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("active", active);
        map.put("activated-by", activatedBy);
        map.put("activated-at", activatedAt);
        map.put("block-joins", blockJoins);
        map.put("block-chat", blockChat);
        map.put("block-commands", blockCommands);
        map.put("block-interactions", blockInteractions);
        map.put("title", title);
        map.put("subtitle", subtitle);
        map.put("broadcast", broadcast);
        map.put("kick-message", kickMessage);
        map.put("commands", commands == null ? List.of() : commands);
        return map;
    }

    public static PanicState fromMap(Map<?, ?> map) {
        if (map == null) {
            return inactive();
        }
        return new PanicState(
                bool(map.get("active")),
                str(map.get("activated-by")),
                lng(map.get("activated-at")),
                bool(map.get("block-joins")),
                bool(map.get("block-chat")),
                bool(map.get("block-commands")),
                bool(map.get("block-interactions")),
                str(map.get("title")),
                str(map.get("subtitle")),
                str(map.get("broadcast")),
                str(map.get("kick-message")),
                stringList(map.get("commands")));
    }

    private static List<String> stringList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<String> out = new ArrayList<>(list.size());
        for (Object o : list) {
            out.add(String.valueOf(o));
        }
        return out;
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

    private static long lng(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }
}
