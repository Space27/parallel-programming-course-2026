package lab3.routes;

public interface RouteFinder extends AutoCloseable {

    String name();

    QueryResult find(int from, int to, int day);

    default void resetStats() {
    }

    @Override
    default void close() {
    }
}

