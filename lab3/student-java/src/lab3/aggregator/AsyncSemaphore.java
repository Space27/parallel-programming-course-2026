package lab3.aggregator;

import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

public final class AsyncSemaphore {

    private static final CompletableFuture<Void> COMPLETED = CompletableFuture.completedFuture(null);

    private final AtomicInteger permits;
    private final Queue<CompletableFuture<Void>> waiters = new ConcurrentLinkedQueue<>();

    public AsyncSemaphore(int permits) {
        this.permits = new AtomicInteger(permits);
    }

    public CompletableFuture<Void> acquire() {
        while (true) {
            int current = permits.get();
            if (current > 0) {
                if (permits.compareAndSet(current, current - 1)) {
                    return COMPLETED;
                }
            } else {
                CompletableFuture<Void> future = new CompletableFuture<>();
                waiters.add(future);
                drain();
                return future;
            }
        }
    }

    public void release() {
        permits.incrementAndGet();
        drain();
    }

    private void drain() {
        while (true) {
            int current = permits.get();
            if (current <= 0 || waiters.peek() == null) {
                return;
            }
            if (!permits.compareAndSet(current, current - 1)) {
                continue;
            }
            CompletableFuture<Void> next = waiters.poll();
            if (next == null) {
                permits.incrementAndGet();
                continue;
            }
            if (!next.complete(null)) {
                permits.incrementAndGet();
            }
        }
    }
}
