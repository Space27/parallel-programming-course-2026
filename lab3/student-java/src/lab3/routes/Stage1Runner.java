package lab3.routes;

import lab3.routes.routefinder.RouteFinder;

import java.io.PrintStream;
import java.util.Arrays;
import java.util.List;

public final class Stage1Runner {

    private Stage1Runner() {
    }

    /**
     * Прогрев JIT
     */
    public static void warmup(RouteFinder finder, List<Query> queries, int iterations) {
        if (iterations <= 0) return;

        long sum = 0;
        for (int i = 0; i < iterations; ++i) {
            for (Query q : queries) {
                sum += finder.find(q.fromId(), q.toId(), q.day()).count();
            }
        }

        System.err.println(sum);
    }

    /**
     * Стандартный запуск для check.sh (печатает Q1..Q20 и top-10 в out)
     */
    public static void runAndPrint(RouteFinder finder, List<Query> queries, PrintStream out) {
        for (Query q : queries) {
            long start = System.nanoTime();
            QueryResult result = finder.find(q.fromId(), q.toId(), q.day());
            long ms = (System.nanoTime() - start) / 1_000_000L;

            out.printf("Q%d %s %s %d count=%d ms=%d%n",
                    q.index(), q.fromCode(), q.toCode(), q.day(), result.count(), ms);
            for (Route route : result.topRoutes()) {
                out.println("  " + route);
            }
        }
    }

    /**
     * Режим замера медианы из runs прогонов
     */
    public static void benchmarkMedian(RouteFinder finder, List<Query> targetQueries, int runs, PrintStream err) {
        for (Query q : targetQueries) {
            long[] samplesNanos = new long[runs];
            long count = 0;

            for (int i = 0; i < runs; ++i) {
                long start = System.nanoTime();
                QueryResult res = finder.find(q.fromId(), q.toId(), q.day());
                samplesNanos[i] = System.nanoTime() - start;
                count = res.count();
            }

            Arrays.sort(samplesNanos);
            double medianMs = (runs % 2 == 0 ? (samplesNanos[runs / 2 - 1] + samplesNanos[runs / 2]) / 2. : samplesNanos[runs / 2]) / 1_000_000.;
            double minMs = samplesNanos[0] / 1_000_000.;
            double maxMs = samplesNanos[runs - 1] / 1_000_000.;
            err.printf("BENCHMARK mode=%s Q%-2d (%s->%s) min=%.1f median=%.1f max=%.1f ms (count=%d)%n",
                    finder.name(), q.index(), q.fromCode(), q.toCode(), minMs, medianMs, maxMs, count);
        }
    }
}
