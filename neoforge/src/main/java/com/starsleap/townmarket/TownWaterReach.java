package com.starsleap.townmarket;

import java.util.function.IntBinaryOperator;

/** Water samples are depths at one waterline: land, cliffs and waterfalls return zero. */
final class TownWaterReach {
    private TownWaterReach() {}

    static boolean navigable(IntBinaryOperator depth, int from, int to, int step) {
        for (int d = from; d <= to; d += step) {
            for (int w : new int[]{-3, 0, 3}) {
                if (depth.applyAsInt(d, w) < 2) return false;
            }
        }
        return true;
    }

    static boolean openLake(IntBinaryOperator depth, int from, int step) {
        // The harbor needs a broad same-level basin beyond its quay or water gate, not river-width water.
        int rows = 0, spacious = 0;
        for (int d = from; d <= from + 108; d += step) {
            int open = 0, deep = 0;
            for (int w = -36; w <= 36; w += 6) {
                int y = depth.applyAsInt(d, w);
                if (y >= 2) open++;
                if (y >= 4) deep++;
            }
            if (depth.applyAsInt(d, 0) < 3 || open < 10) return false;
            if (deep >= 9) spacious++;
            rows++;
        }
        return spacious * 4 >= rows * 3;
    }
}
