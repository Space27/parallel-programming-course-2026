package lab3.routes.routefinder;

import lab3.routes.QueryResult;
import lab3.routes.ScheduleIndex;

import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;
import java.util.concurrent.atomic.AtomicInteger;

public class ForkJoinRouteFinder implements RouteFinder {

    private final ScheduleIndex direct;
    private final ScheduleIndex reverse;
    private final int threshold;
    private final ForkJoinPool pool;
    private final boolean prune;
    private final AtomicInteger worstPrice = new AtomicInteger(Integer.MAX_VALUE);
    private final ThreadStats stats;

    public ForkJoinRouteFinder(ScheduleIndex direct, ScheduleIndex reverse, int threads, int threshold, boolean prune, boolean collectStats) {
        this.direct = direct;
        this.reverse = reverse;
        this.threshold = threshold;
        this.pool = new ForkJoinPool(threads);
        this.prune = prune;
        this.stats = ThreadStats.create(collectStats);
    }

    @Override
    public String name() {
        return "forkjoin";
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
        long range = direct.flightsRange(from, MINUTES_IN_DAY * day, MINUTES_IN_DAY * (day + 1) - 1);

        return pool.invoke(new FirstTask(from, to, ScheduleIndex.rangeFrom(range), ScheduleIndex.rangeTo(range)));
    }

    @Override
    public void close() {
        pool.close();
    }

    private void updateWorstPrice(int candidate) {
        if (prune && candidate < worstPrice.getOpaque()) {
            worstPrice.accumulateAndGet(candidate, Math::min);
        }
    }

    private QueryResult computeSecondLeaf(
            int from, int to, int firstTo, int firstDep, int firstPrice, int firstId, int f2Start, int f2End
    ) {
        QueryResult result = new QueryResult();
        long startNanos = stats.start();

        long routes = RouteSearchUtils.searchSecondRange(
                direct, reverse, from, to,
                firstTo, firstDep, firstPrice, firstId,
                f2Start, f2End, result, worstPrice.getOpaque(), prune
        );

        updateWorstPrice(result.worstPrice());
        stats.record(startNanos, routes);

        return result;
    }

    private final class FirstTask extends RecursiveTask<QueryResult> {

        private final int from;
        private final int to;
        private final int start;
        private final int end;

        FirstTask(int from, int to, int start, int end) {
            this.from = from;
            this.to = to;
            this.start = start;
            this.end = end;
        }

        @Override
        protected QueryResult compute() {
            if (end - start <= 1) {
                int firstTo = direct.to(from, start);
                int firstDep = direct.dep(from, start);
                int firstArr = direct.arr(from, start);
                int firstPrice = direct.price(from, start);
                int firstId = direct.flightId(from, start);

                if (firstTo == to) {
                    QueryResult directResult = new QueryResult();
                    directResult.addCount(1);
                    directResult.offer(firstPrice, firstArr - firstDep, firstId, -1, -1);
                    stats.record(0, 1L); // вызов System.nanoTime стоит +- как код выше, поэтому можно пренебречь
                    return directResult;
                }

                long secondRange = direct.flightsRange(firstTo, firstArr + 60, firstArr + 360);

                return new SecondTask(from, to, firstTo, firstDep, firstPrice, firstId,
                        ScheduleIndex.rangeFrom(secondRange), ScheduleIndex.rangeTo(secondRange))
                        .compute();
            } else {
                int mid = (start + end) >>> 1;
                FirstTask left = new FirstTask(from, to, start, mid);
                FirstTask right = new FirstTask(from, to, mid, end);

                left.fork();
                QueryResult rightRes = right.compute();
                QueryResult leftRes = left.join();

                leftRes.merge(rightRes);
                updateWorstPrice(leftRes.worstPrice());
                return leftRes;
            }
        }
    }

    private final class SecondTask extends RecursiveTask<QueryResult> {

        private final int from;
        private final int to;
        private final int firstTo;
        private final int firstDep;
        private final int firstPrice;
        private final int firstId;
        private final int start;
        private final int end;

        SecondTask(
                int from, int to, int firstTo, int firstDep, int firstPrice, int firstId, int start, int end
        ) {
            this.from = from;
            this.to = to;
            this.firstTo = firstTo;
            this.firstDep = firstDep;
            this.firstPrice = firstPrice;
            this.firstId = firstId;
            this.start = start;
            this.end = end;
        }

        @Override
        protected QueryResult compute() {
            if (end - start <= threshold) {
                return computeSecondLeaf(from, to, firstTo, firstDep, firstPrice, firstId, start, end);
            }

            int mid = (start + end) >>> 1;
            SecondTask left = new SecondTask(from, to, firstTo, firstDep, firstPrice, firstId, start, mid);
            SecondTask right = new SecondTask(from, to, firstTo, firstDep, firstPrice, firstId, mid, end);

            left.fork();
            QueryResult rightRes = right.compute();
            QueryResult leftRes = left.join();

            leftRes.merge(rightRes);
            updateWorstPrice(leftRes.worstPrice());
            return leftRes;
        }
    }
}
