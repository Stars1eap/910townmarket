package com.starsleap.townmarket;

import java.util.Arrays;
import java.util.Random;

/** Standalone test: no Minecraft runtime or test framework required. */
public final class TownRoadGradesTest {
    public static void main(String[] args) {
        int[] hill = new int[81];
        for (int i = 0; i < hill.length; i++) hill[i] = Math.min(i, 80 - i) / 3;
        int[] fitted = TownRoadGrades.fit(0, 0, hill);
        require(fitted[40] >= 10, "main road should follow the broad ridge rather than trench it");
        int[] spike = new int[81];
        spike[41] = 70;
        require(Arrays.equals(new int[81], TownRoadGrades.fit(0, 0, spike)), "ignore isolated spikes");
        var random = new Random(910);
        for (int n = 1; n < 150; n++) {
            int reach = (n + 1) / 2;
            for (int to = -reach; to <= reach; to++) {
                int[] terrain = random.ints(n + 1, -50, 50).toArray();
                int[] grade = TownRoadGrades.fit(0, to, terrain);
                require(grade[0] == 0 && grade[n] == to, "preserve both fixed endpoints");
                for (int i = 1; i <= n; i++) {
                    require(Math.abs(grade[i] - grade[i - 1]) <= (i % 2 == 0 || i == n ? 1 : 0),
                            "keep grade steps walkable");
                }
            }
        }
        System.out.println("TownRoadGrades: ridge, spike, and all reachable endpoints passed");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
