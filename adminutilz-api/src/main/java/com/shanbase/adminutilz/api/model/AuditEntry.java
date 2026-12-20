package com.shanbase.adminutilz.api.model;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public record AuditEntry(long timestamp, UUID actorUuid, String actorName,
                         String action, String target, String details) {

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("timestamp", timestamp);
        map.put("actor-uuid", actorUuid == null ? null : actorUuid.toString());
        map.put("actor-name", actorName);
        map.put("action", action);
        map.put("target", target);
        map.put("details", details);
        return map;
    }

    public static AuditEntry fromMap(Map<?, ?> map) {
        if (map == null) {
            return null;
        }
        String uuid = str(map.get("actor-uuid"));
        return new AuditEntry(
                lng(map.get("timestamp")),
                uuid == null ? null : UUID.fromString(uuid),
                str(map.get("actor-name")),
                str(map.get("action")),
                str(map.get("target")),
                str(map.get("details")));
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static long lng(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }
}
