package com.starsleap.townmarket;

public final class TownFinalLayoutTest {
    public static void main(String[] args) {
        for (int last = 1; last <= 40; last++) {
            for (int end = -last / 2; end <= last / 2; end++) {
                int[] terrain = new int[last + 1];
                for (int i = 0; i < terrain.length; i++) terrain[i] = i % 3 == 0 ? 20 : -10;
                int[] levels = TownRoadGrades.fitHalfSteps(0, end, terrain);
                equal(2, levels[0]);
                equal(2 * (end + 1), levels[last]);
                for (int i = 1; i <= last; i++) {
                    if (Math.abs(levels[i] - levels[i - 1]) > 1) throw new AssertionError("Road rise exceeds half a block");
                }
            }
        }
        for (int base = -12; base <= 12; base++) {
            for (int end = base - 10; end <= base + 10; end++) {
                int previous = base;
                for (int step = 0; step <= 10; step++) {
                    int level = TownRoadGrades.halfStepAt(base, end, step, 10);
                    if (Math.abs(level - previous) > 1) throw new AssertionError("Bridge approach jumps");
                    equal(level, 2 * (TownRoadGrades.pavementY(level) + 1) - (level & 1));
                    previous = level;
                }
                equal(end, previous);
            }
        }
        // Both ends must match the existing street; the middle five rows share the underpass roof.
        for (int last = 63; last <= 73; last++) {
            for (int end = -last - 2; end <= last + 2; end++) {
                for (int bias : new int[]{-1000, 0, 1000}) {
                    var bridge = TownRoadGrades.bridgeProfile(29, last - 29, 0, end, bias);
                    if (Math.abs(end) > last - 4) {
                        equal(null, bridge);
                        continue;
                    }
                    if (bridge == null) throw new AssertionError("Feasible bridge skipped");
                    equal(0, bridge.levelAt(0));
                    equal(end, bridge.levelAt(last));
                    for (int row = 27; row <= 31; row++) equal(bridge.crown(), bridge.levelAt(row));
                    for (int row = 1; row <= last; row++) {
                        if (Math.abs(bridge.levelAt(row) - bridge.levelAt(row - 1)) > 1) {
                            throw new AssertionError("Bridge does not meet existing road at half-block grade");
                        }
                    }
                }
            }
        }
        var dry = TownShoreLanding.find(40, 100, 100, ignored -> 0, (x, d) -> true);
        equal(new TownShoreLanding(0, 100), dry);
        var across = TownShoreLanding.find(40, 100, 102, ignored -> 0, (x, d) -> x == 12 && d == 99);
        equal(new TownShoreLanding(12, 99), across);
        equal(0, across.center(40, 40, 0));
        equal(12, across.center(99, 40, 0));
        for (int d = 41; d <= 99; d++) {
            if (Math.abs(across.center(d, 40, 0) - across.center(d - 1, 40, 0)) > 1) {
                throw new AssertionError("Shore approach jumps across columns");
            }
        }
        equal(new TownShoreLanding(0, 65), TownShoreLanding.find(40, 100, 102, ignored -> 0,
                (x, d) -> x == 0 && d <= 65));
        equal(new TownShoreLanding(0, 100), TownShoreLanding.find(40, 100, 102, ignored -> 0,
                (x, d) -> d == 103)); // No land within the allocated generation area.
        equal(0.0, TownTerritory.distanceTo(1000, -1000, 504, 1499, -1499));
        equal(4128.0, TownTerritory.distanceTo(1000, -1000, 504, 5632, -1000));
        equal(4127.0, TownTerritory.distanceTo(1000, -1000, 504, 5631, -1504));
        equal(5000.0, TownTerritory.distanceTo(1000, -1000, 504, -2504, 3504));
        if (!TownTerritory.contains(-40, 70, 504, 464, -434)
                || TownTerritory.contains(-40, 70, 504, 465, -434)) throw new AssertionError("Town edge");
    }

    private static void equal(Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) throw new AssertionError("Expected " + expected + "; got " + actual);
    }
}
