package lab3.routes.routefinder;

import lab3.routes.QueryResult;
import lab3.routes.ScheduleIndex;

final class RouteSearchUtils {

    private RouteSearchUtils() {
    }

    /**
     * Перебирает вторые рейсы [f2Start, f2End) из firstTo и соответствующие третьи рейсы в to.
     */
    static long searchSecondRange(ScheduleIndex direct, ScheduleIndex reverse,
                                  int from, int to,
                                  int firstTo, int firstDep, int firstPrice, int firstId,
                                  int f2Start, int f2End,
                                  QueryResult result, int worstPrice, boolean prune
    ) {
        long found = 0;

        for (int f2 = f2Start; f2 < f2End; ++f2) {
            int secondTo = direct.to(firstTo, f2);
            if (secondTo == from) continue;

            int secondArr = direct.arr(firstTo, f2);
            int secondId = direct.flightId(firstTo, f2);
            int basePrice = firstPrice + direct.price(firstTo, f2);

            if (secondTo == to) {
                ++found;
                result.offer(basePrice, secondArr - firstDep, firstId, secondId, -1);
                worstPrice = Math.min(worstPrice, result.worstPrice());
            } else {
                long thirdRange = reverse.flightsRange(to, secondTo, secondArr + 60, secondArr + 360);
                int f3Start = ScheduleIndex.rangeFrom(thirdRange), f3End = ScheduleIndex.rangeTo(thirdRange);
                found += f3End - f3Start;

                int maxF3Price = prune ? worstPrice - basePrice : Integer.MAX_VALUE;
                if (maxF3Price < 10) continue;

                for (int f3 = f3Start; f3 < f3End; ++f3) {
                    int p3 = reverse.price(to, f3);
                    if (p3 <= maxF3Price) {
                        result.offer(
                                basePrice + p3, reverse.arr(to, f3) - firstDep, firstId, secondId, reverse.flightId(to, f3)
                        );
                        if (prune && result.worstPrice() < worstPrice) {
                            worstPrice = result.worstPrice();
                            maxF3Price = worstPrice - basePrice;
                            if (maxF3Price < 10) break;
                        }
                    }
                }
            }
        }

        result.addCount(found);
        return found;
    }
}
