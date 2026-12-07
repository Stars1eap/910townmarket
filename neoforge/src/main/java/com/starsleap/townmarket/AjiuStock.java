package com.starsleap.townmarket;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.BiPredicate;

final class AjiuStock {
    private static final int DAY_TICKS = 24_000;
    private static final int MIDNIGHT = 18_000;
    private static final List<Shelf> SHELVES = List.of(
            new Shelf(ProcurementRules.BASIC, 5, 8, 16),
            new Shelf(ProcurementRules.WORKSHOP, 2, 3, 8),
            new Shelf(ProcurementRules.RARE, 1, 1, 2)
    );

    private long day = Long.MIN_VALUE;
    private Map<String, Integer> remaining = new LinkedHashMap<>();

    boolean refresh(long overworldTime, Map<String, List<String>> pools, long worldSeed,
                    BiPredicate<String, String> eligible) {
        long nextDay = Math.floorDiv(overworldTime, DAY_TICKS)
                + (Math.floorMod(overworldTime, DAY_TICKS) >= MIDNIGHT ? 1 : 0);
        if (nextDay <= day) {
            return false;
        }
        var nextStock = new LinkedHashMap<String, Integer>();
        Random random = new Random(worldSeed ^ Long.rotateLeft(nextDay * 0x9E3779B97F4A7C15L, 21));
        for (Shelf shelf : SHELVES) {
            List<String> pool = pools.get(shelf.stage());
            if (pool == null) {
                continue;
            }
            List<String> candidates = new ArrayList<>(pool.stream()
                    .filter(item -> item != null && eligible.test(item, shelf.stage()))
                    .distinct().sorted().toList());
            Collections.shuffle(candidates, random);
            int count = Math.min(shelf.slots(), candidates.size());
            if (count > 0 && candidates.subList(0, count).stream().allMatch(this::listed)) {
                for (int i = count; i < candidates.size(); i++) {
                    if (!listed(candidates.get(i))) {
                        Collections.swap(candidates, count - 1, i);
                        break;
                    }
                }
            }
            for (String item : candidates.subList(0, count)) {
                nextStock.put(item, random.nextInt(shelf.min(), shelf.max() + 1));
            }
        }
        remaining = nextStock;
        day = nextDay;
        return true;
    }

    long day() {
        return day;
    }

    Map<String, Integer> offers() {
        return Map.copyOf(remaining);
    }

    boolean listed(String item) {
        return remaining.containsKey(item);
    }

    int remaining(String item) {
        return Math.max(0, remaining.getOrDefault(item, 0));
    }

    boolean take(String item, int quantity) {
        int available = remaining(item);
        if (quantity <= 0 || quantity > available) {
            return false;
        }
        remaining.put(item, available - quantity);
        return true;
    }

    private record Shelf(String stage, int slots, int min, int max) {
    }
}
