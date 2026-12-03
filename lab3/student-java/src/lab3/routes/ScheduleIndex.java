package lab3.routes;

import lab3.Schedule;

import java.util.Arrays;
import java.util.stream.IntStream;

public final class ScheduleIndex {

    // long = (otherEnd << 49) | (dep << 25) | flightId
    private final long[][] index;

    private final int[][] arr;
    private final int[][] price;
    private final int[][] to;           // только в прямом индексе: в обратном to всегда равен аэропорту корзины
    private final int[][] otherOffsets; // только в обратном индексе: границы [start, end) для каждого otherEnd

    private ScheduleIndex(int airports, boolean reverse) {
        this.index = new long[airports][];
        this.arr = new int[airports][];
        this.price = new int[airports][];
        this.to = reverse ? null : new int[airports][];
        this.otherOffsets = reverse ? new int[airports][] : null;
    }

    public static ScheduleIndex direct(Schedule schedule) {
        return create(schedule, false);
    }

    public static ScheduleIndex reverse(Schedule schedule) {
        return create(schedule, true);
    }

    public long flightsRange(int airport, int after, int before) {
        return flightsRange(airport, 0, after, before);
    }

    /**
     * Находит все рейсы в заданном интервале времени из (до) заданного аэропорта
     * <br> Пример: reverse.flightsRange(To, X, a, b) даёт рейсы X -> To с вылетом в [a, b].
     *
     * @param airport  корзина индекса (вылет в прямом, прилёт в обратном)
     * @param otherEnd аэропорт на другом конце рейса (в прямом индексе 0)
     * @param after    минимальное время вылета включительно
     * @param before   максимальное время вылета включительно
     * @return диапазон позиций [from, to) в корзине; распаковка: {@link #rangeFrom(long)}, {@link #rangeTo(long)}
     */
    public long flightsRange(int airport, int otherEnd, int after, int before) {
        long[] arr = index[airport];
        int sliceStart = otherOffsets != null ? otherOffsets[airport][otherEnd] : 0;
        int sliceEnd = otherOffsets != null ? otherOffsets[airport][otherEnd + 1] : arr.length;
        int from = lowerBound(arr, sliceStart, sliceEnd, pack(otherEnd, after, 0));
        int to = upperBound(arr, from, sliceEnd, pack(otherEnd, before, 0x1FFFFFF));
        return (((long) from) << 32) | (to & 0xFFFFFFFFL);
    }

    public static int rangeFrom(long range) {
        return (int) (range >>> 32);
    }

    public static int rangeTo(long range) {
        return (int) range;
    }

    public int flightId(int airport, int pos) {
        return unpackFlightId(index[airport][pos]);
    }

    public int dep(int airport, int pos) {
        return unpackDep(index[airport][pos]);
    }

    public int arr(int airport, int pos) {
        return arr[airport][pos];
    }

    public int price(int airport, int pos) {
        return price[airport][pos];
    }

    /**
     * Только для прямого индекса.
     */
    public int to(int airport, int pos) {
        return to[airport][pos];
    }

    private static int unpackFlightId(long packed) {
        return (int) (packed & 0x1FFFFFFL);
    }

    private static int unpackDep(long packed) {
        return (int) ((packed >>> 25) & 0xFFFFFFL);
    }

    private static int unpackOtherEnd(long packed) {
        return (int) (packed >>> 49);
    }

    private static ScheduleIndex create(Schedule schedule, boolean reverse) {
        ScheduleIndex scheduleIndex = new ScheduleIndex(schedule.nAirports, reverse);
        int[] count = new int[schedule.nAirports];

        for (int i = 0; i < schedule.nFlights; ++i) {
            ++count[reverse ? schedule.to(i) : schedule.from(i)];
        }

        for (int a = 0; a < scheduleIndex.index.length; ++a) {
            scheduleIndex.index[a] = new long[count[a]];
        }

        for (int i = 0; i < schedule.nFlights; ++i) {
            int group = reverse ? schedule.to(i) : schedule.from(i);
            int otherEnd = reverse ? schedule.from(i) : 0;
            scheduleIndex.index[group][--count[group]] = pack(otherEnd, schedule.dep(i), i);
        }

        IntStream.range(0, scheduleIndex.index.length).parallel().forEach(a -> {
            long[] keys = scheduleIndex.index[a];
            Arrays.sort(keys);

            int[] arr = new int[keys.length];
            int[] price = new int[keys.length];
            int[] to = reverse ? null : new int[keys.length];
            for (int i = 0; i < keys.length; ++i) {
                int id = unpackFlightId(keys[i]);
                arr[i] = schedule.arr(id);
                price[i] = schedule.price(id);
                if (to != null) to[i] = schedule.to(id);
            }
            scheduleIndex.arr[a] = arr;
            scheduleIndex.price[a] = price;
            if (to != null) {
                scheduleIndex.to[a] = to;
            } else {
                scheduleIndex.otherOffsets[a] = buildOtherOffsets(keys, scheduleIndex.index.length);
            }
        });

        return scheduleIndex;
    }

    private static int[] buildOtherOffsets(long[] keys, int nAirports) {
        int[] offsets = new int[nAirports + 1];
        int prevEnd = 0;
        for (int i = 0; i < keys.length; ++i) {
            int otherEnd = unpackOtherEnd(keys[i]);
            while (prevEnd < otherEnd) {
                offsets[++prevEnd] = i;
            }
        }
        while (prevEnd < nAirports) {
            offsets[++prevEnd] = keys.length;
        }
        return offsets;
    }

    private static long pack(int otherEnd, int dep, int flightId) {
        return ((long) otherEnd << 49) | ((dep & 0xFFFFFFL) << 25) | (flightId & 0x1FFFFFFL);
    }

    private static int lowerBound(long[] arr, int lo, int hi, long targetKey) {
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (arr[mid] < targetKey) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    private static int upperBound(long[] arr, int lo, int hi, long targetKey) {
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (arr[mid] <= targetKey) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }
}