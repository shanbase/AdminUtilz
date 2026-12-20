package com.shanbase.adminutilz.api.model;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public record IpRecord(UUID playerUuid, String playerName, String ip, long timestamp,
                       String country, String countryCode, String city) {

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("uuid", playerUuid.toString());
        map.put("name", playerName);
        map.put("ip", ip);
        map.put("timestamp", timestamp);
        map.put("country", country);
        map.put("country-code", countryCode);
        map.put("city", city);
        return map;
    }

    public static IpRecord fromMap(Map<?, ?> map) {
        return new IpRecord(
                UUID.fromString(String.valueOf(map.get("uuid"))),
                str(map.get("name")),
                str(map.get("ip")),
                lng(map.get("timestamp")),
                str(map.get("country")),
                str(map.get("country-code")),
                str(map.get("city")));
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static long lng(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }
}
