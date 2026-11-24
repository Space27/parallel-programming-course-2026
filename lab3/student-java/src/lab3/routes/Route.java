package lab3.routes;

public record Route(int price, int duration, int f1, int f2, int f3) implements Comparable<Route> {

    @Override
    public int compareTo(Route o) {
        if (price != o.price) return Integer.compare(price, o.price);
        if (duration != o.duration) return Integer.compare(duration, o.duration);
        if (f1 != o.f1) return Integer.compare(f1, o.f1);
        if (f2 != o.f2) return Integer.compare(f2, o.f2);
        return Integer.compare(f3, o.f3);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(36);
        sb.append(price).append(' ').append(duration).append(' ').append(f1);
        if (f2 >= 0) {
            sb.append('-').append(f2);
            if (f3 >= 0) sb.append('-').append(f3);
        }
        return sb.toString();
    }
}
