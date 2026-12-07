package com.starsleap.townmarket;

import java.util.function.IntUnaryOperator;

/** Selects the nearest reachable dry landing to the road's proposed end, inside the sampled terrain. */
record TownShoreLanding(int x, int distance) {
    interface DryLanding { boolean test(int x, int distance); }

    static TownShoreLanding find(int start, int end, int limit, IntUnaryOperator originalCenter, DryLanding dry) {
        int nominalX = originalCenter.applyAsInt(end);
        if (dry.test(nominalX, end)) return new TownShoreLanding(nominalX, end);
        TownShoreLanding best = new TownShoreLanding(nominalX, end);
        int bestScore = Integer.MAX_VALUE;
        for (int d = start + 1; d <= limit; d++) {
            int center = originalCenter.applyAsInt(d);
            int reach = Math.min(96, d - start);
            for (int x = center - reach; x <= center + reach; x++) {
                int score = (x - nominalX) * (x - nominalX) + (d - end) * (d - end);
                if (score < bestScore && dry.test(x, d)) {
                    best = new TownShoreLanding(x, d);
                    bestScore = score;
                }
            }
        }
        return best;
    }

    int center(int at, int start, int baselineAt, int baselineEnd) {
        if (at <= start) return baselineAt;
        return baselineAt + (int) Math.round((x - baselineEnd) * (at - start) / (double) (distance - start));
    }

    int center(int at, int start, int straightBaseline) {
        return center(at, start, straightBaseline, straightBaseline);
    }
}
