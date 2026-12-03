package lab3.routes;

import lab3.Schedule;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public record Query(int index, String fromCode, String toCode, int fromId, int toId, int day) {

    public static List<Query> loadAll(Path path, Schedule schedule) throws IOException {
        List<String> lines = Files.readAllLines(path).stream().filter(l -> !l.isBlank()).toList();
        List<Query> queries = new ArrayList<>();

        for (int i = 0; i < lines.size(); ++i) {
            String line = lines.get(i).trim();
            String[] parts = line.split("\\s+");
            String fromCode = parts[0];
            String toCode = parts[1];
            int day = Integer.parseInt(parts[2]);

            int fromId = schedule.airportId(fromCode);
            int toId = schedule.airportId(toCode);

            if (fromId < 0) throw new IllegalArgumentException("unknown airport " + fromCode + " in query " + (i + 1));
            if (toId < 0) throw new IllegalArgumentException("unknown airport " + toCode + " in query " + (i + 1));

            queries.add(new Query(i + 1, fromCode, toCode, fromId, toId, day));
        }

        return queries;
    }
}
