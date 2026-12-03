package lab3.routes;

import java.nio.file.Path;

public record Stage1Config(
        String mode,
        int threads,
        int threshold,
        int warmup,
        int runs,
        boolean threadStats,
        boolean bench,
        boolean prune,
        Path schedulePath,
        Path queriesPath,
        Path outputPath // null -> System.out
) {

    public static Stage1Config parse(String[] args) {
        String mode = "seq";
        int threads = Runtime.getRuntime().availableProcessors();
        int threshold = 64;
        int warmup = 1;
        int runs = 5;
        boolean threadStats = false;
        boolean bench = false;
        boolean prune = true;
        Path schedulePath = Path.of("data/schedule.bin");
        Path queriesPath = Path.of("data/queries.txt");
        Path outputPath = null;

        int positional = 0;
        for (int i = 0; i < args.length; ++i) {
            switch (args[i]) {
                case "--mode", "-m" -> mode = args[++i];
                case "--threads", "-t" -> threads = Integer.parseInt(args[++i]);
                case "--threshold", "-th" -> threshold = Integer.parseInt(args[++i]);
                case "--warmup", "-w" -> warmup = Integer.parseInt(args[++i]);
                case "--runs", "-r" -> runs = Integer.parseInt(args[++i]);
                case "--thread-stats", "-ts" -> threadStats = true;
                case "--bench", "-b" -> bench = true;
                case "--no-prune", "-np" -> prune = false;
                case "--schedule", "-s" -> schedulePath = Path.of(args[++i]);
                case "--queries", "-q" -> queriesPath = Path.of(args[++i]);
                case "--output", "-o" -> outputPath = Path.of(args[++i]);
                default -> {
                    String arg = args[i];
                    if (arg.startsWith("-")) throw new IllegalArgumentException("unknown option: " + arg);
                    switch (positional++) {
                        case 0 -> mode = arg;
                        case 1 -> threads = Integer.parseInt(arg);
                        case 2 -> threshold = Integer.parseInt(arg);
                        default -> throw new IllegalArgumentException("too many positional arguments: " + arg);
                    }
                }
            }
        }

        if (threads < 1) throw new IllegalArgumentException("threads must be >= 1");
        if (threshold < 1) throw new IllegalArgumentException("threshold must be >= 1");
        if (runs < 1) throw new IllegalArgumentException("runs must be >= 1");
        if (warmup < 0) throw new IllegalArgumentException("warmup must be >= 0");

        return new Stage1Config(
                mode, threads, threshold, warmup, runs, threadStats, bench, prune, schedulePath, queriesPath, outputPath
        );
    }
}

