package lab3.routes;

import java.util.Arrays;

public final class QueryResult {

    private static final int K = 10;

    private long count = 0;
    private int size = 0;
    private final Route[] top = new Route[K];

    private int worstIdx = 0;
    private Route worst = null;

    public void addCount(long delta) {
        this.count += delta;
    }

    public int worstPrice() {
        return size == K ? worst.price() : Integer.MAX_VALUE;
    }

    public void offer(int price, int duration, int f1, int f2, int f3) {
        if (size == K && price > worst.price()) return;
        insert(new Route(price, duration, f1, f2, f3));
    }

    public QueryResult merge(QueryResult other) {
        count += other.count;
        for (int i = 0; i < other.size; ++i) {
            insert(other.top[i]);
        }
        return this;
    }

    private void insert(Route r) {
        if (size < K) {
            top[size++] = r;
            if (size == K) recalculateWorst();
        } else if (r.compareTo(worst) < 0) {
            top[worstIdx] = r;
            recalculateWorst();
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
        int maxIdx = 0;
        for (int i = 1; i < size; i++) {
            if (top[i].compareTo(top[maxIdx]) > 0) {
                maxIdx = i;
            }
        }
        worstIdx = maxIdx;
        worst = top[maxIdx];
    }
}
