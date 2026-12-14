import java.util.HashMap;
import java.util.Map;

final class StudentWorker {

    static int partition(String category, int partitions) {
        return Math.floorMod(category.hashCode(), partitions);
    }

    static void map(Broker.Chunk chunk, int partitions, int level, Broker broker) throws Exception {
        for (String s : chunk.rows()) {
            String[] split = s.split(",", -1);
            if ("PAID".equals(split[split.length - 1])) {
                broker.append(partition(split[1], partitions), split[0], split[1], Long.parseLong(split[2]));
            }
        }
        broker.ack(chunk.tag());
    }

    static void reduce(int partition, int level, Broker broker) throws Exception {
        Map<String, Long> sums = new HashMap<>();

        int next = broker.offset(partition);
        while (true) {
            Broker.Batch batch = broker.read(partition, next, 64);
            if (batch.state() == Broker.State.EOF) {
                break;
            } else if (batch.state() == Broker.State.WAIT) {
                Thread.sleep(5);
            } else if (batch.state() == Broker.State.RECORDS) {
                for (Broker.Record rec : batch.records()) {
                    sums.merge(rec.category(), rec.value(), Long::sum);
                }
                next = batch.records().get(batch.records().size() - 1).offset() + 1;
                broker.commit(partition, next);
            }
        }

        for (Map.Entry<String, Long> entry : sums.entrySet()) {
            broker.result(partition, entry.getKey(), entry.getValue());
        }
    }
}
