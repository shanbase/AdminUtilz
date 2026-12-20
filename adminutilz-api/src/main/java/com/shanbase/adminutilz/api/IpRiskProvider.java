package com.shanbase.adminutilz.api;

import com.shanbase.adminutilz.api.model.IpInfo;
import java.util.concurrent.CompletableFuture;

public interface IpRiskProvider {
    default String id() {
        return "noop";
    }

    CompletableFuture<IpInfo> assess(String ip);

    IpRiskProvider NOOP = ip -> CompletableFuture.completedFuture(IpInfo.unknown(ip));
}
