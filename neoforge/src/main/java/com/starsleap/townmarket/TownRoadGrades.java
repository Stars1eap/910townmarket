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
}
