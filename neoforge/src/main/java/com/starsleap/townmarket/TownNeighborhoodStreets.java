package com.starsleap.townmarket;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Seeded guides for the local streets, not mandatory centerlines. Terrain picks the actual route. */
final class TownNeighborhoodStreets {
    private TownNeighborhoodStreets() {}

    record Corridor(int row, int reach, int bank, int shoulder, int end) {
        int center(int outward) {
            double t = Math.clamp(outward / (double) reach, 0, 1);
            if (t < .36) return row + interpolate(0, bank, t / .36);
            if (t < .72) return row + interpolate(bank, shoulder, (t - .36) / .36);
            return row + interpolate(shoulder, end, (t - .72) / .28);
        }

        private static int interpolate(int a, int b, double t) {
            return a + (int) Math.round((b - a) * t * t * (3 - 2 * t));
        }
    }

    static List<Corridor> corridors(int extent, SplittableRandom random) {
        return corridors(extent, random, false);
    }

    static List<Corridor> openCityCorridors(int extent, SplittableRandom random) {
        var guides = new ArrayList<Corridor>();
        for (int row = -extent + random.nextInt(38, 63); row <= extent - 30;) {
            boolean local = guides.size() % 3 == 1;
            int reach = extent * (local ? random.nextInt(52, 75) : random.nextInt(79, 105)) / 100;
            int bend = random.nextInt(13, 31) * (random.nextBoolean() ? 1 : -1);
            guides.add(new Corridor(row, reach, bend / 2, bend + random.nextInt(-14, 15), bend));
            row += local ? random.nextInt(37, 54) : random.nextInt(46, 73);
        }
        return List.copyOf(guides);
    }

    static List<Corridor> networkCorridors(int extent, SplittableRandom random) {
        var guides = new ArrayList<Corridor>();
        for (int row = -extent + random.nextInt(32, 49); row <= extent - 30; row += random.nextInt(32, 51)) {
            int reach = extent * random.nextInt(82, 103) / 100;
            int bend = random.nextInt(10, 25) * (random.nextBoolean() ? 1 : -1);
            guides.add(new Corridor(row, reach, bend / 3, bend + random.nextInt(-10, 11), bend));
        }
        return List.copyOf(guides);
    }

    static List<Corridor> corridors(int extent, SplittableRandom random, boolean dense) {
        var guides = new ArrayList<Corridor>();
        int row = -extent + random.nextInt(31, 56);
        while (row <= extent - 32) {
            int reach = Math.round(extent * (dense ? random.nextInt(66, 104) : random.nextInt(51, 80)) / 100.0f);
            int end = random.nextBoolean() ? random.nextInt(11, 27) : -random.nextInt(11, 27);
            int bank = end / 3 + random.nextInt(-9, 10);
            int shoulder = 2 * end / 3 + random.nextInt(-7, 8);
            guides.add(new Corridor(row, reach, bank, shoulder, end));
            row += dense ? random.nextInt(27, 43) : random.nextInt(37, 64);
        }
        return List.copyOf(guides);
    }
}
