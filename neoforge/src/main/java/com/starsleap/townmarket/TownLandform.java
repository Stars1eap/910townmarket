package com.starsleap.townmarket;

import java.util.Arrays;
import java.util.function.IntBinaryOperator;

/** Bounded cut/fill shared by the no-chunk survey and the saved contour plan. */
final class TownLandform {
    static final int CIVIC_X = 74;
    static final int CIVIC_NORTH = -46;
    static final int CIVIC_SOUTH = 82;
    static final int MAX_CUT = 20;
    static final int MAX_FILL = 16;
    private static final int CIVIC_FEATHER = 44;
    static final int WALL_FEATHER = 46;

    record Bench(int floor, double earthwork) {}

    private TownLandform() {}

    static Bench civicBench(IntBinaryOperator surface, int centerX, int centerZ, int sea, int ceiling) {
        int[] heights = new int[20 * 17];
        int count = 0, min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (int dx = -CIVIC_X; dx <= CIVIC_X + 7; dx += 8) {
            for (int dz = CIVIC_NORTH; dz <= CIVIC_SOUTH; dz += 8) {
                int y = surface.applyAsInt(centerX + Math.min(dx, CIVIC_X), centerZ + dz);
                if (y < sea || y > ceiling + MAX_CUT) return null;
                min = Math.min(min, y);
                max = Math.max(max, y);
                if (max - min > MAX_CUT + MAX_FILL) return null;
                heights[count++] = y;
            }
        }
        int lower = Math.max(sea, max - MAX_CUT), upper = Math.min(ceiling, min + MAX_FILL);
        if (lower > upper) return null;
        Arrays.sort(heights, 0, count);
        int floor = Math.clamp(heights[count / 2], lower, upper);
        int altered = 0;
        for (int i = 0; i < count; i++) altered += Math.abs(heights[i] - floor);
        return new Bench(floor, altered / (double) count);
    }

    static double civicWeight(int x, int z) {
        int dx = Math.max(0, Math.abs(x) - CIVIC_X);
        int dz = Math.max(0, Math.max(CIVIC_NORTH - z, z - CIVIC_SOUTH));
        return feather(Math.hypot(dx, dz), CIVIC_FEATHER);
    }

    // Keep buildings, paving and an immediate shoulder at the legacy height; relax only open land.
    static int relaxedSurface(int natural, int legacy, int distanceToWork, double civicWeight) {
        double t = Math.clamp((distanceToWork - 2) / 7.0, 0, 1);
        double weight = t * t * (3 - 2 * t) * civicWeight;
        return legacy + (int) Math.round(Math.clamp(natural - legacy, -8, 8) * weight);
    }

    static double feather(double distance, double width) {
        double t = 1 - Math.clamp(distance / width, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
