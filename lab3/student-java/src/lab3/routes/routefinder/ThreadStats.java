package lab3.routes.routefinder;

import java.util.Comparator;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

public sealed interface ThreadStats {

    static ThreadStats create(boolean enabled) {
        return enabled ? new Active() : ThreadStatsStub.INSTANCE;
    }

    long start();

    void record(long startNanos, long routes);

    void reset();

    void print();

    final class ThreadStatsStub implements ThreadStats {

        static final ThreadStatsStub INSTANCE = new ThreadStatsStub();

        private ThreadStatsStub() {
        }

        @Override
        public long start() {
            return 0L;
        }

        @Override
        public void record(long startNanos, long routes) {
        }

        @Override
        public void reset() {
        }

        @Override
        public void print() {
        }
    }

    final class Active implements ThreadStats {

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

        @Override
        public long start() {
            return System.nanoTime();
        }

        @Override
        public void record(long startNanos, long routes) {
            long elapsed = startNanos == 0 ? 0 : System.nanoTime() - startNanos;
            Bucket bucket = local.get();
            bucket.workNanos += elapsed;
            bucket.routes += routes;
        }

        @Override
        public void reset() {
            for (Bucket b : buckets) {
                b.workNanos = 0;
                b.routes = 0;
            }
        }

        @Override
        public void print() {
            buckets.stream()
                    .sorted(Comparator.comparingInt((Bucket b) -> b.threadName.length())
                            .thenComparing(b -> b.threadName))
                    .forEach(b -> System.err.printf("  %-25s time=%.1f ms  routes=%d%n",
                            b.threadName, b.workNanos / 1_000_000.0, b.routes));
        }
    }
}
