package lab3.routes.routefinder;

import lab3.routes.QueryResult;
import lab3.routes.ScheduleIndex;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

public class PoolRouteFinder implements RouteFinder {

    private final ScheduleIndex direct;
    private final ScheduleIndex reverse;
    private final boolean prune;
    private final ExecutorService executor;
    private final AtomicInteger worstPrice = new AtomicInteger(Integer.MAX_VALUE);
    private final ThreadStats stats;

    public PoolRouteFinder(ScheduleIndex direct, ScheduleIndex reverse, int threads, boolean prune, boolean collectStats) {
        this.direct = direct;
        this.reverse = reverse;
        this.prune = prune;
        this.executor = Executors.newFixedThreadPool(threads);
        this.stats = ThreadStats.create(collectStats);
    }

    @Override
    public String name() {
        return "pool";
    }

    @Override
    public void resetStats() {
        stats.reset();
    }

    @Override
    public void printStats() {
        stats.print();
    }

    @Override
    public QueryResult find(int from, int to, int day) {
        worstPrice.set(Integer.MAX_VALUE);
        long firstRange = direct.flightsRange(from, MINUTES_IN_DAY * day, MINUTES_IN_DAY * (day + 1) - 1);
        int f1Start = ScheduleIndex.rangeFrom(firstRange), f1End = ScheduleIndex.rangeTo(firstRange);

        List<Future<QueryResult>> futures = new ArrayList<>();
        for (int i = f1Start; i < f1End; ++i) {
            int flight = i;
            futures.addLast(executor.submit(() -> {
                QueryResult result = new QueryResult();
                long startNanos = stats.start();
                int firstTo = direct.to(from, flight);
                int firstDep = direct.dep(from, flight);
                int firstArr = direct.arr(from, flight);
                int firstPrice = direct.price(from, flight);
                int firstId = direct.flightId(from, flight);

                if (firstTo == to) {
                    result.addCount(1);
                    result.offer(firstPrice, firstArr - firstDep, firstId, -1, -1);
                    stats.record(startNanos, 1L);
                    return result;
                }

                long secondRange = direct.flightsRange(firstTo, firstArr + 60, firstArr + 360);
                int f2Start = ScheduleIndex.rangeFrom(secondRange), f2End = ScheduleIndex.rangeTo(secondRange);
                long routes = RouteSearchUtils.searchSecondRange(
                        direct, reverse, from, to,
                        firstTo, firstDep, firstPrice, firstId,
                        f2Start, f2End, result, worstPrice.getOpaque(), prune
                );

                updateWorstPrice(result.worstPrice());
                stats.record(startNanos, routes);
                return result;
            }));
        }

        return futures.stream()
                .map(f -> {
                    try {
                        return f.get();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    } catch (ExecutionException e) {
                        throw new RuntimeException(e);
                    }
                })
                .reduce(QueryResult::merge)
                .orElseGet(QueryResult::new);
    }

    @Override
    public void close() {
        executor.close();
    }

    private void updateWorstPrice(int candidate) {
        if (prune && candidate < worstPrice.getOpaque()) {
            worstPrice.accumulateAndGet(candidate, Math::min);
        }
    }
}
