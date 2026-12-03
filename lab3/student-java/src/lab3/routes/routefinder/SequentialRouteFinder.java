package lab3.routes.routefinder;

import lab3.routes.QueryResult;
import lab3.routes.ScheduleIndex;

public class SequentialRouteFinder implements RouteFinder {

    private final ScheduleIndex direct;
    private final ScheduleIndex reverse;
    private final boolean prune;
    private final ThreadStats stats;

    public SequentialRouteFinder(ScheduleIndex direct, ScheduleIndex reverse, boolean prune, boolean collectStats) {
        this.direct = direct;
        this.reverse = reverse;
        this.prune = prune;
        this.stats = ThreadStats.create(collectStats);
    }

    @Override
    public String name() {
        return "sequential";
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
        QueryResult result = new QueryResult();

        long startNanos = stats.start();

        long firstRange = direct.flightsRange(from, MINUTES_IN_DAY * day, MINUTES_IN_DAY * (day + 1) - 1);
        int f1End = ScheduleIndex.rangeTo(firstRange);

        for (int f1 = ScheduleIndex.rangeFrom(firstRange); f1 < f1End; ++f1) {
            int firstTo = direct.to(from, f1);
            int firstDep = direct.dep(from, f1);
            int firstArr = direct.arr(from, f1);
            int firstPrice = direct.price(from, f1);
            int firstId = direct.flightId(from, f1);

            if (firstTo == to) {
                result.addCount(1);
                result.offer(firstPrice, firstArr - firstDep, firstId, -1, -1);
            } else {
                long secondRange = direct.flightsRange(firstTo, firstArr + 60, firstArr + 360);

                RouteSearchUtils.searchSecondRange(
                        direct, reverse, from, to, firstTo, firstDep, firstPrice, firstId,
                        ScheduleIndex.rangeFrom(secondRange), ScheduleIndex.rangeTo(secondRange),
                        result, result.worstPrice(), prune
                );
            }
        }

        stats.record(startNanos, result.count());

        return result;
    }
}
