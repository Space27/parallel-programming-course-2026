package lab3.routes;

import lab3.Schedule;

import java.io.BufferedOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.util.List;

public class Main {

    public static void main(String[] args) throws Exception {
        Stage1Config cfg = Stage1Config.parse(args);

        Schedule schedule = Schedule.open(cfg.schedulePath());
        ScheduleIndex direct = ScheduleIndex.direct(schedule);
        ScheduleIndex reverse = ScheduleIndex.reverse(schedule);

        List<Query> queries = Query.loadAll(cfg.queriesPath(), schedule);

        System.err.printf("CONFIG mode=%s threads=%d threshold=%d%n", cfg.mode(), cfg.threads(), cfg.threshold());
        try (RouteFinder finder = createFinder(cfg, schedule, direct, reverse, cfg.threadStats())) {
            Stage1Runner.warmup(finder, queries, cfg.warmup());
            finder.resetStats();
            if (cfg.threadStats()) {
                // Распределение нагрузки
                Query q1 = queries.getFirst();

                finder.find(q1.fromId(), q1.toId(), q1.day());
            } else if (cfg.bench()) {
                // Общий замер
                List<Query> targetQueries = List.of(
                        queries.get(0),  // Q1
                        queries.get(1),  // Q2
                        queries.get(5),  // Q6
                        queries.get(14)  // Q15
                );
                Stage1Runner.benchmarkMedian(finder, targetQueries, cfg.runs(), System.err);
            } else {
                // Обычный запуск
                PrintStream out = (cfg.outputPath() == null)
                        ? System.out
                        : new PrintStream(new BufferedOutputStream(Files.newOutputStream(cfg.outputPath())));
                try {
                    Stage1Runner.runAndPrint(finder, queries, out);
                } finally {
                    if (cfg.outputPath() != null) {
                        out.close();
                    }
                }
            }
        }
    }

    private static RouteFinder createFinder(
            Stage1Config cfg, Schedule schedule, ScheduleIndex direct, ScheduleIndex reverse, boolean printStats
    ) {
        return switch (cfg.mode().toLowerCase()) {
            case "seq" -> null;
            default -> throw new IllegalArgumentException("Unknown mode: " + cfg.mode());
        };
    }
}
