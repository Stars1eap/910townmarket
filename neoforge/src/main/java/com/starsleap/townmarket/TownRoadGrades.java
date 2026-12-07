package com.starsleap.townmarket;

import java.util.Arrays;

final class TownRoadGrades {
    private TownRoadGrades() {}

    /** Fit cross-sections to broad terrain changes while reserving enough grade to reach the next fixed landing. */
    static int[] fit(int from, int to, int[] terrain) {
        int last = terrain.length - 1;
        int[] grades = new int[terrain.length];
        int[] window = new int[5];
        grades[0] = from;
        for (int i = 1; i <= last; i++) {
            for (int j = 0; j < window.length; j++) {
                window[j] = terrain[Math.clamp(i + 2 * (j - 2), 0, last)];
            }
            Arrays.sort(window);
            int step = i % 2 == 0 || i == last ? 1 : 0;
            int remaining = (last + 1) / 2 - i / 2 - (i == last && step == 1 ? i % 2 : 0);
            grades[i] = Math.clamp(window[2], Math.max(grades[i - 1] - step, to - remaining),
                    Math.min(grades[i - 1] + step, to + remaining));
        }
        return grades;
    }
    /** Interpolate actual collision heights, including a slab at either endpoint. */
    static int halfStepAt(int start, int end, int distance, int length) {
        if (length <= 0 || Math.abs(end - start) > length) {
            throw new IllegalArgumentException("Landing is outside the half-step grade");
        }
        return start + (int) Math.round((end - start) * distance / (double) length);
    }

    static int pavementY(int level) {
        return Math.floorDiv(level - 1, 2);
    }

    record BridgeProfile(int north, int south, int northRun, int southRun, int halfPlateau, int crown) {
        int levelAt(int row) {
            if (row < northRun) return halfStepAt(north, crown, row, northRun);
            int farStart = northRun + halfPlateau * 2;
            if (row > farStart) return halfStepAt(crown, south, row - farStart, southRun);
            return crown;
        }
    }

    /** Returns no crossing when the existing road cannot accommodate two ramps and a flat underpass roof. */
    static BridgeProfile bridgeProfile(int northLength, int southLength, int north, int south, int preferred) {
        for (int halfPlateau = 4; halfPlateau >= 2; halfPlateau--) {
            int northRun = northLength - halfPlateau, southRun = southLength - halfPlateau;
            if (northRun < 1 || southRun < 1) continue;
            int lower = Math.max(north - northRun, south - southRun);
            int upper = Math.min(north + northRun, south + southRun);
            if (lower <= upper) {
                return new BridgeProfile(north, south, northRun, southRun, halfPlateau,
                        Math.clamp(preferred, lower, upper));
            }
        }
        return null;
    }

    /** Least raise of an already continuous grade that keeps each of several water spans dry. */
    static int[] raiseOverWater(int[] base, int[] waterClearance) {
        int[] deck = base.clone();
        for (int i = 0; i < deck.length; i++) {
            deck[i] = Math.max(deck[i], waterClearance[i]);
            if (i > 0) deck[i] = Math.max(deck[i], deck[i - 1] - 1);
        }
        for (int i = deck.length - 2; i >= 0; i--) deck[i] = Math.max(deck[i], deck[i + 1] - 1);
        return deck;
    }

    /** Surface in half-block units: odd levels are bottom slabs, even levels are full blocks. */
    static int[] fitHalfSteps(int from, int to, int[] terrain) {
        return fitHalfStepsToLevels(2 * (from + 1), 2 * (to + 1), terrain);
    }

    static int[] fitHalfStepsToLevels(int from, int target, int[] terrain) {
        int last = terrain.length - 1;
        int[] levels = new int[terrain.length];
        int[] window = new int[5];
        levels[0] = from;
        for (int i = 1; i <= last; i++) {
            for (int j = 0; j < window.length; j++) {
                window[j] = terrain[Math.clamp(i + 2 * (j - 2), 0, last)];
            }
            Arrays.sort(window);
            int remaining = last - i;
            levels[i] = Math.clamp(2 * (window[2] + 1), Math.max(levels[i - 1] - 1, target - remaining),
                    Math.min(levels[i - 1] + 1, target + remaining));
        }
        return levels;
    }
}
