package lab3.routes;

import java.util.Arrays;

public final class QueryResult {

    private static final int K = 10;

    private long count = 0;
    private int size = 0;
    private final Route[] top = new Route[K];

    private int worstIdx = 0;

    public void addCount(long delta) {
        this.count += delta;
    }

    public void offer(int price, int duration, int flights, int f1, int f2, int f3) {
        if (size == K && price > top[worstIdx].price()) {
            return;
        }

        Route candidate = new Route(price, duration, flights, f1, f2, f3);

        if (size < K) {
            top[size++] = candidate;
            if (size == K) {
                recalculateWorst();
            }
            return;
        }

        if (candidate.compareTo(top[worstIdx]) >= 0) {
            return;
        }

        top[worstIdx] = candidate;
        recalculateWorst();
    }

    public void merge(QueryResult other) {
        this.count += other.count;
        for (int i = 0; i < other.size; ++i) {
            Route r = other.top[i];
            if (size < K) {
                top[size++] = r;
                if (size == K) {
                    recalculateWorst();
                }
            } else if (r.compareTo(top[worstIdx]) < 0) {
                top[worstIdx] = r;
                recalculateWorst();
            }
        }
    }


    public long count() {
        return count;
    }

    public Route[] topRoutes() {
        Route[] result = Arrays.copyOf(top, size);
        Arrays.sort(result);
        return result;
    }

    private void recalculateWorst() {
        for (int i = 0; i < size; ++i) {
            if (top[i].compareTo(top[worstIdx]) > 0) {
                worstIdx = i;
            }
        }
    }
}
