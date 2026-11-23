package lab3.routes;

public record Route(int price, int duration, int flights, int f1, int f2, int f3) implements Comparable<Route> {

    @Override
    public int compareTo(Route o) {
        if (this.price != o.price) {
            return Integer.compare(this.price, o.price);
        }
        if (this.duration != o.duration) {
            return Integer.compare(this.duration, o.duration);
        }
        if (this.f1 != o.f1) {
            return Integer.compare(this.f1, o.f1);
        }

        int secondA = this.flights >= 2 ? this.f2 : -1;
        int secondB = o.flights >= 2 ? o.f2 : -1;
        if (secondA != secondB) {
            return Integer.compare(secondA, secondB);
        }
        int thirdA = this.flights >= 3 ? this.f3 : -1;
        int thirdB = o.flights >= 3 ? o.f3 : -1;
        return Integer.compare(thirdA, thirdB);
    }

    // "7950 513 1406231-5301638"
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(36);
        sb.append(price).append(' ').append(duration).append(' ').append(f1);
        if (flights >= 2) {
            sb.append('-').append(f2);
            if (flights == 3) {
                sb.append('-').append(f3);
            }
        }
        return sb.toString();
    }
}
