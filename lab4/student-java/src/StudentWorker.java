import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class StudentWorker {

    static int partition(String category, int partitions) {
        return Math.floorMod(category.hashCode(), partitions);
    }

    static void map(Broker.Chunk chunk, int partitions, int level, Broker broker) throws Exception {
        if (level == 1) {
            for (String s : chunk.rows()) {
                String[] split = s.split(",", -1);
                if ("PAID".equals(split[split.length - 1])) {
                    broker.append(partition(split[1], partitions), split[0], split[1], Long.parseLong(split[2]));
                }
            }
        } else if (level >= 2) {
            Map<String, Long> sums = new HashMap<>();

            for (String s : chunk.rows()) {
                String[] split = parseRow(s);
                if (split == null) broker.dlq(s);
                else if ("PAID".equals(split[3])) {
                    sums.merge(split[1], Long.parseLong(split[2]), Long::sum);
                }
            }

            for (Map.Entry<String, Long> entry : sums.entrySet()) {
                broker.append(partition(entry.getKey(), partitions), chunk.id() + ":" + entry.getKey(), entry.getKey(), entry.getValue());
            }
        }
        broker.ack(chunk.tag());
    }

    static void reduce(int partition, int level, Broker broker) throws Exception {
        Map<String, Long> sums = new HashMap<>();
        Set<String> seenKeys = new HashSet<>();

        int next = broker.offset(partition);
        while (true) {
            Broker.Batch batch = broker.read(partition, next, 64);
            if (batch.state() == Broker.State.EOF) {
                break;
            } else if (batch.state() == Broker.State.WAIT) {
                Thread.sleep(5);
            } else if (batch.state() == Broker.State.RECORDS) {
                for (Broker.Record rec : batch.records()) {
                    if (seenKeys.add(rec.key())) sums.merge(rec.category(), rec.value(), Long::sum);
                }
                next = batch.records().get(batch.records().size() - 1).offset() + 1;
                broker.commit(partition, next);
            }
        }

        for (Map.Entry<String, Long> entry : sums.entrySet()) {
            broker.result(partition, entry.getKey(), entry.getValue());
        }
    }

    static String[] parseRow(String raw) {
        String[] split = raw.split(",", -1);

        try {
            if (split.length != 4 || split[0].isBlank() || split[1].isBlank()
                    || split[2].startsWith("+") || split[2].startsWith("-") || Long.parseLong(split[2]) < 0
                    || !("PAID".equals(split[3]) || "PENDING".equals(split[3]) || "CANCELLED".equals(split[3]))) {
                return null;
            }
        } catch (NumberFormatException ignored) {
            return null;
        }

        return split;
    }
}
