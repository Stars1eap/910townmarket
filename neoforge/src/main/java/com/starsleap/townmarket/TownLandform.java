package com.starsleap.townmarket;

import java.util.Arrays;
import java.util.function.IntBinaryOperator;

/** Bounded cut/fill shared by the no-chunk survey and the saved contour plan. */
final class TownLandform {
    static final int CIVIC_X = 74;
    static final int CIVIC_NORTH = -46;
    static final int CIVIC_SOUTH = 82;
    static final int CROSS_MARKET_Z = 55;
    static final int CIVIC_COURT_REACH = 74;
    static final int CIVIC_COURT_EDGE = 90;
    static final int CIVIC_CURVE_DEPTH = 5;
    static final int COURT_X = CIVIC_COURT_EDGE + 5;
    static final int COURT_NORTH = CROSS_MARKET_Z - CIVIC_COURT_REACH - 5;
    static final int COURT_SOUTH = CROSS_MARKET_Z + CIVIC_COURT_REACH + 5;
    private static final int MAX_APPROACH_RELIEF = 10;
    private static final int SURVEY_STEP = 8;
    static final int MAX_CUT = 20;
    static final int MAX_FILL = 16;
    private static final int CIVIC_FEATHER = 44;
    static final int WALL_FEATHER = 46;

    record Bench(int floor, double earthwork) {}

    private TownLandform() {}

    static Bench civicBench(IntBinaryOperator surface, int centerX, int centerZ, int sea, int ceiling) {
        int widthSteps = Math.ceilDiv(2 * COURT_X, SURVEY_STEP);
        int lengthSteps = Math.ceilDiv(COURT_SOUTH - COURT_NORTH, SURVEY_STEP);
        int[] heights = new int[(widthSteps + 1) * (lengthSteps + 1)];
        int count = 0, min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (int i = 0; i <= widthSteps; i++) {
            int dx = Math.min(-COURT_X + SURVEY_STEP * i, COURT_X);
            for (int j = 0; j <= lengthSteps; j++) {
                int dz = Math.min(COURT_NORTH + SURVEY_STEP * j, COURT_SOUTH);
                int y = surface.applyAsInt(centerX + dx, centerZ + dz);
                if (y < sea || y > ceiling + MAX_CUT) return null;
                min = Math.min(min, y);
                max = Math.max(max, y);
                if (max - min > MAX_CUT + MAX_FILL) return null;
                heights[count++] = y;
            }
        }
        int lower = Math.max(sea, max - MAX_CUT), upper = Math.min(ceiling, min + MAX_FILL);
        // The median of the court minimizes earthwork, but cannot put the plaza at the
        // bottom of a basin or on top of a pedestal relative to the four adjoining streets.
        for (int side : new int[]{-1, 1}) {
            for (boolean lateral : new boolean[]{false, true}) {
                int approach = approachMedian(surface, centerX, centerZ, side, lateral);
                if (approach < sea) return null;
                lower = Math.max(lower, approach - MAX_APPROACH_RELIEF);
                upper = Math.min(upper, approach + MAX_APPROACH_RELIEF);
            }
        }
        if (lower > upper) return null;
        Arrays.sort(heights, 0, count);
        int floor = Math.clamp(heights[count / 2], lower, upper);
        int altered = 0;
        for (int i = 0; i < count; i++) altered += Math.abs(heights[i] - floor);
        return new Bench(floor, altered / (double) count);
    }

    private static int approachMedian(IntBinaryOperator surface, int x, int z, int side, boolean lateral) {
        int[] samples = new int[9];
        int i = 0;
        for (int depth = 8; depth <= 24; depth += 8) {
            for (int across = -12; across <= 12; across += 12) {
                int dx = lateral ? side * (COURT_X + depth) : across;
                int dz = lateral ? CROSS_MARKET_Z + across : (side < 0 ? COURT_NORTH : COURT_SOUTH) + side * depth;
                samples[i++] = surface.applyAsInt(x + dx, z + dz);
            }
        }
        Arrays.sort(samples);
        return samples[4];
    }

    static int civicTrackOffset(int x, int z, boolean curved) {
        int dx = Math.abs(x), dz = Math.abs(z);
        int edge = CIVIC_COURT_EDGE + (curved ? courtArc(dz, CIVIC_COURT_REACH) : 0);
        int reach = civicForecourtReach(dx, curved);
        return Math.min(Math.min(dx, dz), Math.min(Math.abs(dx - edge), Math.abs(dz - reach)));
    }

    static int civicForecourtReach(int x, boolean curved) {
        return CIVIC_COURT_REACH + (curved ? courtArc(Math.abs(x), CIVIC_COURT_EDGE) : 0);
    }

    private static int courtArc(int distance, int end) {
        // Hold a straight landing at each axis and corner, then use a smooth outward bow, away from the civic wings.
        if (distance <= 14 || distance >= end - 8) return 0;
        double t = (distance - 14.0) / (end - 22);
        return (int) Math.round(CIVIC_CURVE_DEPTH * Math.pow(Math.sin(Math.PI * t), 2));
    }

    static double civicWeight(int x, int z) {
        return civicWeight(x, z, false);
    }

    static double civicWeight(int x, int z, boolean network) {
        int dx = Math.max(0, Math.abs(x) - civicHalfWidth(network));
        int dz = Math.max(0, Math.max(civicNorth(network) - z, z - civicSouth(network)));
        return feather(Math.hypot(dx, dz), CIVIC_FEATHER);
    }

    static int civicHalfWidth(boolean network) { return network ? COURT_X : CIVIC_X; }
    static int civicNorth(boolean network) { return network ? COURT_NORTH : CIVIC_NORTH; }
    static int civicSouth(boolean network) { return network ? COURT_SOUTH : CIVIC_SOUTH; }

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
