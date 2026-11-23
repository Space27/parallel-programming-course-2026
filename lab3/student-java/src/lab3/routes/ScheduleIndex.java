package lab3.routes;

import lab3.Schedule;

import java.util.Arrays;

public class ScheduleIndex {

    // long = (filterAirport << 49) | (dep << 25) | flightId
    private final long[][] index;

    private ScheduleIndex(int airports) {
        this.index = new long[airports][];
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
     * Находит все рейсы в заданном интервале времени из заданного аэропорта
     * <br> Пример: reverse.flightsRange(To, X, a, b) даёт рейсы X -> To с вылетом в [a, b].
     * @param airport  корзина индекса (вылет в прямом, прилёт в обратном)
     * @param otherEnd аэропорт на другом конце рейса (в прямом индексе 0)
     * @param after    минимальное время вылета включительно
     * @param before   максимальное время вылета включительно
     * @return диапазон позиций [from, to) в {@link #raw(int)}: from = (int) (r >>> 32), to = (int) r
     */
    public long flightsRange(int airport, int otherEnd, int after, int before) {
        long[] arr = index[airport];
        int from = lowerBound(arr, pack(otherEnd, after, 0));
        int to = upperBound(arr, from, pack(otherEnd, before, 0x1FFFFFF));
        return (((long) from) << 32) | (to & 0xFFFFFFFFL);
    }

    public long[] raw(int airport) {
        return index[airport];
    }

    public static int unpackFlightId(long packed) {
        return (int) (packed & 0x1FFFFFFL);
    }

    public static int unpackDep(long packed) {
        return (int) ((packed >>> 25) & 0xFFFFFFL);
    }

    private static ScheduleIndex create(Schedule schedule, boolean reverse) {
        ScheduleIndex scheduleIndex = new ScheduleIndex(schedule.nAirports);
        int[] count = new int[schedule.nAirports];

        for (int i = 0; i < schedule.nFlights; ++i) {
            ++count[reverse ? schedule.to(i) : schedule.from(i)];
        }

        for (int i = 0; i < scheduleIndex.index.length; ++i) {
            scheduleIndex.index[i] = new long[count[i]];
        }

        for (int i = 0; i < schedule.nFlights; ++i) {
            int group = reverse ? schedule.to(i) : schedule.from(i);
            int filter = reverse ? schedule.from(i) : 0;
            scheduleIndex.index[group][--count[group]] = pack(filter, schedule.dep(i), i);
        }

        for (long[] arr : scheduleIndex.index) {
            Arrays.sort(arr);
        }
        return scheduleIndex;
    }

    private static long pack(int filter, int dep, int flightId) {
        return ((long) filter << 49) | ((dep & 0xFFFFFFL) << 25) | (flightId & 0x1FFFFFFL);
    }

    private static int lowerBound(long[] arr, long targetKey) {
        int lo = 0, hi = arr.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (arr[mid] < targetKey) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    private static int upperBound(long[] arr, int start, long targetKey) {
        int lo = start, hi = arr.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (arr[mid] <= targetKey) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }
}
