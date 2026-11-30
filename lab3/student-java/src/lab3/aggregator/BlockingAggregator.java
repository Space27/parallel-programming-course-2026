package lab3.aggregator;

import lab3.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class BlockingAggregator implements Aggregator {

    private static final long SOFT_MARGIN_NANOS = 15_000_000L;
    private static final long HARD_MARGIN_NANOS = 10_000_000L;

    private final ExecutorService workers;
    private final Map<String, Semaphore> limits;
    private final AirlineClient client;
    private final ScheduledThreadPoolExecutor timer;

    public BlockingAggregator(Kit kit) {
        this.client = kit.client();
        this.workers = Executors.newFixedThreadPool(kit.intOption("pool", 200));
        this.limits = kit.limits().entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(
                        Map.Entry::getKey,
                        entry -> new Semaphore(entry.getValue())
                ));
        this.timer = new ScheduledThreadPoolExecutor(1);
        this.timer.setRemoveOnCancelPolicy(true);
    }

    @Override
    public CompletableFuture<Answer> search(Search s) {
        Set<PriceKey> keys = s.routes().stream()
                .flatMap(r -> r.flights().stream())
                .map(Flight::priceKey)
                .collect(Collectors.toUnmodifiableSet());
        if (keys.isEmpty()) return CompletableFuture.completedFuture(Answer.of(s, List.of()));
        Map<PriceKey, PriceResult> results = new ConcurrentHashMap<>();
        AtomicInteger remaining = new AtomicInteger(keys.size());
        CompletableFuture<Answer> result = new CompletableFuture<>();

        List<Future<?>> tasks = new ArrayList<>(keys.size());
        keys.forEach(priceKey -> tasks.add(workers.submit(() -> {
            PriceResult priceResult = null;
            boolean acquired = false;
            try {
                if (limits.get(priceKey.airline()).tryAcquire(s.remainingNanos() - SOFT_MARGIN_NANOS, TimeUnit.NANOSECONDS)) {
                    acquired = true;
                    if (s.remainingNanos() > SOFT_MARGIN_NANOS) {
                        do priceResult = client.get(priceKey, s.id(), s.remaining().minusNanos(SOFT_MARGIN_NANOS));
                        while (priceResult.kind() == PriceResult.Kind.ERR && s.remainingNanos() > SOFT_MARGIN_NANOS);
                    }
                }
            } catch (InterruptedException ignored) {
            } finally {
                if (acquired) limits.get(priceKey.airline()).release();
                if (priceResult != null && priceResult.ok()) results.put(priceKey, priceResult);
                if (remaining.decrementAndGet() == 0 && !result.isDone()) {
                    result.complete(RouteResultUtils.buildAnswer(s, results));
                }
            }
        })));

        ScheduledFuture<?> deadlineTask = timer.schedule(() -> {
            if (!result.isDone()) {
                tasks.forEach(f -> f.cancel(true));
                result.complete(RouteResultUtils.buildAnswer(s, results));
            }
        }, s.remainingNanos() - HARD_MARGIN_NANOS, TimeUnit.NANOSECONDS);
        result.thenRun(() -> deadlineTask.cancel(false));

        return result;
    }

    @Override
    public void close() throws Exception {
        timer.shutdownNow();
        workers.close();
    }
}
