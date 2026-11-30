package lab3.aggregator;

import lab3.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

public class AsyncAggregator implements Aggregator {

    private static final long MARGIN_NANOS = 15_000_000L;

    private final ExecutorService workers;
    private final Map<String, AsyncSemaphore> limits;
    private final AirlineClient client;
    private final ScheduledThreadPoolExecutor timer;

    public AsyncAggregator(Kit kit) {
        this.client = kit.client();
        this.workers = Executors.newFixedThreadPool(
                kit.intOption("pool", Runtime.getRuntime().availableProcessors()));
        this.limits = kit.limits().entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(
                        Map.Entry::getKey,
                        entry -> new AsyncSemaphore(entry.getValue())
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
        CompletableFuture<Answer> result = new CompletableFuture<>();

        Map<PriceKey, PriceCall> activeCalls = new ConcurrentHashMap<>();
        List<CompletableFuture<Void>> permits = new ArrayList<>(keys.size());
        List<CompletableFuture<?>> tasks = new ArrayList<>(keys.size());
        AtomicBoolean done = new AtomicBoolean();

        keys.forEach(priceKey -> {
            CompletableFuture<Void> permit = limits.get(priceKey.airline()).acquire();
            permits.add(permit);

            tasks.add(permit.thenComposeAsync(v ->
                            fetchWithRetry(priceKey, s, activeCalls, done)
                                    .thenAccept(res -> {
                                        if (res != null && res.ok()) results.put(priceKey, res);
                                    })
                                    .whenComplete((r, err) -> limits.get(priceKey.airline()).release()),
                    workers));
        });

        CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new)).thenRun(() -> {
            if (done.compareAndSet(false, true)) {
                result.complete(RouteResultUtils.buildAnswer(s, results));
            }
        });

        ScheduledFuture<?> deadlineTask = timer.schedule(() -> {
            if (done.compareAndSet(false, true)) {
                permits.forEach(p -> p.cancel(false));
                activeCalls.forEach((key, call) -> {
                    if (!call.cancel()) {
                        try {
                            PriceResult res = call.future().getNow(null);
                            if (res != null && res.ok()) results.put(key, res);
                        } catch (CancellationException | CompletionException ignored) {
                        }
                    }
                });
                result.complete(RouteResultUtils.buildAnswer(s, results));
            }
        }, s.remainingNanos() - MARGIN_NANOS, TimeUnit.NANOSECONDS);
        result.thenRun(() -> deadlineTask.cancel(false));

        return result;
    }

    @Override
    public void close() throws Exception {
        timer.shutdownNow();
        workers.close();
    }

    private CompletableFuture<PriceResult> fetchWithRetry(
            PriceKey key, Search s, Map<PriceKey, PriceCall> activeCalls, AtomicBoolean done) {
        if (done.get() || s.remainingNanos() <= MARGIN_NANOS) {
            return CompletableFuture.completedFuture(null);
        }
        PriceCall call = client.getAsync(key, s.id());
        activeCalls.put(key, call);
        if (done.get()) {
            activeCalls.remove(key, call);
            call.cancel();
            return CompletableFuture.completedFuture(null);
        }

        return call.future().thenComposeAsync(res -> {
            activeCalls.remove(key, call);
            if (res.kind() == PriceResult.Kind.ERR && s.remainingNanos() > MARGIN_NANOS) {
                return fetchWithRetry(key, s, activeCalls, done);
            }
            return CompletableFuture.completedFuture(res);
        }, workers);
    }
}
