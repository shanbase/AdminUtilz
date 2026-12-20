package com.shanbase.adminutilz.api.integration;

public interface AlertSink {
    void alert(String event, String message);

    AlertSink NOOP = (event, message) -> {
    };
}
