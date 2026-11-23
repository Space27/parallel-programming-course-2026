package lab3.routes;

public interface RouteFinder {

    String name();

    QueryResult find(int from, int to, int day);
}

