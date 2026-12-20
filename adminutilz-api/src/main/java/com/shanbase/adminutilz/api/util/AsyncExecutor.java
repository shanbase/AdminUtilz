package com.shanbase.adminutilz.api.util;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public interface AsyncExecutor {
    <T> CompletableFuture<T> supply(Supplier<T> task);

    CompletableFuture<Void> run(Runnable task);

    ScheduledFuture<?> schedule(Runnable task, long delayMillis, long periodMillis);

    void shutdown();

    boolean isShutdown();

    static AsyncExecutor wrap(ScheduledExecutorService delegate) {
        return new AsyncExecutor() {
            @Override
            public <T> CompletableFuture<T> supply(Supplier<T> task) {
                return CompletableFuture.supplyAsync(task, delegate);
            }

            @Override
            public CompletableFuture<Void> run(Runnable task) {
                return CompletableFuture.runAsync(task, delegate);
            }

            @Override
            public ScheduledFuture<?> schedule(Runnable task, long delayMillis, long periodMillis) {
                return delegate.scheduleWithFixedDelay(task, delayMillis, periodMillis, TimeUnit.MILLISECONDS);
            }

            @Override
            public void shutdown() {
                delegate.shutdown();
            }

            @Override
            public boolean isShutdown() {
                return delegate.isShutdown();
            }
        };
    }
}
