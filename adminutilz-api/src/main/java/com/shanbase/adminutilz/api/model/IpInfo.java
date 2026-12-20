package com.shanbase.adminutilz.api.model;

import java.util.LinkedHashMap;
import java.util.Map;

public record IpInfo(String ip, String country, String countryCode, String region, String city,
                     String isp, String org, boolean vpn, boolean proxy, boolean tor,
                     boolean datacenter, int riskScore, long checkedAt, String source) {

    public static IpInfo unknown(String ip) {
        return new IpInfo(ip, null, null, null, null, null, null,
                false, false, false, false, 0, System.currentTimeMillis(), "none");
    }

    public boolean flagged() {
        return vpn || proxy || tor || datacenter;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("ip", ip);
        map.put("country", country);
        map.put("country-code", countryCode);
        map.put("region", region);
        map.put("city", city);
        map.put("isp", isp);
        map.put("org", org);
        map.put("vpn", vpn);
        map.put("proxy", proxy);
        map.put("tor", tor);
        map.put("datacenter", datacenter);
        map.put("risk-score", riskScore);
        map.put("checked-at", checkedAt);
        map.put("source", source);
        return map;
    }

    public static IpInfo fromMap(Map<?, ?> map) {
        if (map == null) {
            return null;
        }
        return new IpInfo(
                str(map.get("ip")), str(map.get("country")), str(map.get("country-code")),
                str(map.get("region")), str(map.get("city")), str(map.get("isp")),
                str(map.get("org")), bool(map.get("vpn")), bool(map.get("proxy")),
                bool(map.get("tor")), bool(map.get("datacenter")),
                (int) dbl(map.get("risk-score")), lng(map.get("checked-at")),
                str(map.get("source")));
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
