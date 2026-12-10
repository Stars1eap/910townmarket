package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static com.starsleap.townmarket.TownMarketTownBuilder.PopulationKind.FAMILY;
import static com.starsleap.townmarket.TownMarketTownBuilder.PopulationTask;

/** Assigns an individual to a physical bed and, where practical, a nearby workplace. */
final class TownHouseholdPlan {
    private static final String BED = "household_bed:";
    private static final String PORCH = "household_porch:";
    private static final String TAG = "townmarket910_household_";
    private static final int[][] FAMILIES = {{0, 5, 7, 3}, {12, 11, 14, 9}, {3, 4, 15, 10}, {10, 14, 11, 13}};

    private TownHouseholdPlan() {}

    static boolean isAddress(String address) {
        return address.startsWith("home:") || address.startsWith("district_home:") || address.startsWith("residential_lot:")
                || address.startsWith("farm_home:") || address.startsWith("rural_home:");
    }

    static boolean isHousehold(PopulationTask task) { return task.tag().startsWith(TAG); }

    static List<PopulationTask> plan(BlockPos town, Map<String, BlockPos> posts) {
        var residents = new ArrayList<PopulationTask>();
        var beds = new HashSet<BlockPos>();
        var stands = new HashSet<BlockPos>();
        var usedHouses = new HashSet<BlockPos>();
        var addresses = posts.keySet().stream().filter(key -> key.startsWith(PORCH)).sorted().toList();
        for (String key : addresses) {
            String address = key.substring(PORCH.length());
            BlockPos porch = posts.get(key);
            if (!usedHouses.add(porch)) continue;
            int identity = address.hashCode();
            int style = Math.floorMod(identity ^ (identity >>> 4), FAMILIES.length);
            int count = 2 + Math.floorMod(identity, 3);
            for (int slot = 0; slot < count; slot++) {
                String bedKey = BED + address + ":" + slot;
                BlockPos bed = posts.get(bedKey);
                BlockPos stand = posts.get(bedKey + ":stand");
                if (bed == null || stand == null || beds.contains(bed) || stands.contains(stand)) continue;
                beds.add(bed);
                stands.add(stand);
                int variant = FAMILIES[style][slot];
                residents.add(new PopulationTask(FAMILY, stand, TownHouseholds.homeName(town, identity, slot, variant), variant,
                        "resident", TAG + address.replace(':', '_') + "_" + slot, List.of(bed, porch)));
            }
        }
        // One adult per work post. Do not assign a child or retiree to a full work shift.
        var work = posts.entrySet().stream().filter(e -> job(e.getKey()) != null)
                .sorted(Map.Entry.comparingByKey()).toList();
        var workSpots = new HashSet<BlockPos>();
        for (var site : work) {
            String role = job(site.getKey());
            BlockPos point = site.getValue();
            if (!workSpots.add(point)) continue;
            var candidate = java.util.stream.IntStream.range(0, residents.size()).boxed()
                    .filter(i -> {
                        var r = residents.get(i);
                        return r.role().equals("resident") && !TownResident.isChildVariant(r.variant())
                                && !TownResident.isElderVariant(r.variant()) && r.pos().distSqr(point) <= 72 * 72;
                    }).min(Comparator.comparingDouble(i -> residents.get(i).pos().distSqr(point)));
            if (candidate.isPresent()) {
                int i = candidate.get();
                var r = residents.get(i);
                residents.set(i, new PopulationTask(FAMILY, r.pos(), r.name(), r.variant(), role, r.tag(),
                        List.of(r.route().getFirst(), r.route().get(1), point)));
            }
        }
        return List.copyOf(residents);
    }

    private static String job(String key) {
        if (key.startsWith("farmer:") || key.startsWith("garden_farmer:")) return "crop_worker";
        if (key.startsWith("herder:")) return "herder";
        if (key.startsWith("beekeeper:")) return "beekeeper";
        return null;
    }
}
