package lab3.routes.routefinder;

import lab3.routes.QueryResult;

public interface RouteFinder extends AutoCloseable {

    int MINUTES_IN_DAY = 1440;

    String name();

    QueryResult find(int from, int to, int day);

    default void resetStats() {
    }

    default void printStats() {
    }

    @Override
    default void close() {
    }
}

