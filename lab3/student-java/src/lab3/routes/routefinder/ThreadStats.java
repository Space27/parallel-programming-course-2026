package lab3.routes.routefinder;

import java.util.Comparator;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class ThreadStats {

    private static final class Bucket {
        final String threadName;
        long workNanos;
        long routes;

        Bucket(String threadName) {
            this.threadName = threadName;
        }
    }

    private final Queue<Bucket> buckets = new ConcurrentLinkedQueue<>();
    private final ThreadLocal<Bucket> local = ThreadLocal.withInitial(() -> {
        Bucket bucket = new Bucket(Thread.currentThread().getName());
        buckets.add(bucket);
        return bucket;
    });

    public void record(long workNanos, long routes) {
        Bucket bucket = local.get();
        bucket.workNanos += workNanos;
        bucket.routes += routes;
    }

    public void print() {
        buckets.stream()
                .sorted(Comparator.comparingInt((Bucket b) -> b.threadName.length())
                        .thenComparing(b -> b.threadName))
                .forEach(b -> System.err.printf("  %-25s time=%.1f ms  routes=%d%n",
                        b.threadName, b.workNanos / 1_000_000.0, b.routes));
    }
}
