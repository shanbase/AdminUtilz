package com.shanbase.adminutilz.modules.security;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.shanbase.adminutilz.api.IpRiskProvider;
import com.shanbase.adminutilz.api.model.IpInfo;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;

public class HttpIpRiskProvider implements IpRiskProvider {
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private final String apiKey;
    private final String endpoint;
    private final boolean useProxyCheck;
    private final Logger logger;

    public HttpIpRiskProvider(String apiKey, String endpoint, boolean useProxyCheck, Logger logger) {
        this.apiKey = apiKey;
        this.endpoint = endpoint;
        this.useProxyCheck = useProxyCheck;
        this.logger = logger;
    }

    @Override
    public String id() {
        return useProxyCheck ? "proxycheck" : "ip-api";
    }

    @Override
    public CompletableFuture<IpInfo> assess(String ip) {
        if (ip == null || ip.isEmpty() || "127.0.0.1".equals(ip) || ip.startsWith("::1")
                || ip.startsWith("192.168.") || ip.startsWith("10.")
                || ip.startsWith("172.16.") || ip.startsWith("127.")) {
            return CompletableFuture.completedFuture(IpInfo.unknown(ip));
        }
        String url = useProxyCheck
                ? "https://proxycheck.io/v2/" + ip + "?key=" + apiKey + "&vpn=3&asn=1"
                : "http://ip-api.com/json/" + ip + "?fields=status,country,countryCode,regionName,city,isp,org,proxy,hosting";
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(8))
                .header("User-Agent", "AdminUtilz/1.0")
                .GET()
                .build();
        return http.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() != 200) {
                        return IpInfo.unknown(ip);
                    }
                    try {
                        return useProxyCheck ? parseProxyCheck(ip, response.body())
                                : parseIpApi(ip, response.body());
                    } catch (Exception e) {
                        logger.log(Level.FINE, "IP lookup parse failed for " + ip, e);
                        return IpInfo.unknown(ip);
                    }
                })
                .exceptionally(t -> IpInfo.unknown(ip));
    }

    private IpInfo parseProxyCheck(String ip, String body) {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        JsonObject data = root.has(ip) ? root.getAsJsonObject(ip) : root;
        boolean proxy = data.has("proxy") && !"no".equals(data.get("proxy").getAsString());
        boolean vpn = data.has("type") && "VPN".equalsIgnoreCase(data.get("type").getAsString());
        boolean tor = data.has("type") && "TOR".equalsIgnoreCase(data.get("type").getAsString());
        int risk = data.has("risk") ? data.get("risk").getAsInt() : 0;
        return new IpInfo(ip,
                str(data, "country"), str(data, "isocode"), str(data, "region"), str(data, "city"),
                str(data, "isp"), str(data, "org"), vpn, proxy, tor, false, risk,
                System.currentTimeMillis(), "proxycheck");
    }

    private IpInfo parseIpApi(String ip, String body) {
        JsonObject data = JsonParser.parseString(body).getAsJsonObject();
        if (data.has("status") && !"success".equals(data.get("status").getAsString())) {
            return IpInfo.unknown(ip);
        }
        boolean proxy = data.has("proxy") && data.get("proxy").getAsBoolean();
        boolean hosting = data.has("hosting") && data.get("hosting").getAsBoolean();
        return new IpInfo(ip,
                str(data, "country"), str(data, "countryCode"), str(data, "regionName"), str(data, "city"),
                str(data, "isp"), str(data, "org"), false, proxy, false, hosting, proxy ? 50 : 0,
                System.currentTimeMillis(), "ip-api");
    }

    private static String str(JsonObject obj, String key) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsString() : null;
    }
}
