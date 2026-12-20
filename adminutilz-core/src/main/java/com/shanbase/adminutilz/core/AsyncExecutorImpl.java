package com.shanbase.adminutilz.core;

import com.shanbase.adminutilz.api.util.AsyncExecutor;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public final class AsyncExecutorImpl {
    private AsyncExecutorImpl() {
    }

    public static BoundedAsyncExecutor create(int threads) {
        return new BoundedAsyncExecutor(threads);
    }

    public static final class BoundedAsyncExecutor implements AsyncExecutor {
        private final ScheduledExecutorService delegate;

        private BoundedAsyncExecutor(int threads) {
            this.delegate = Executors.newScheduledThreadPool(Math.max(1, threads), new ThreadFactory() {
                private int count;

                @Override
                public Thread newThread(Runnable r) {
                    Thread thread = new Thread(r, "AdminUtilz-Async-" + (++count));
                    thread.setDaemon(true);
                    return thread;
                }
            });
        }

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

        public void awaitTermination(long timeout, TimeUnit unit) throws InterruptedException {
            delegate.awaitTermination(timeout, unit);
        }
    }
}
