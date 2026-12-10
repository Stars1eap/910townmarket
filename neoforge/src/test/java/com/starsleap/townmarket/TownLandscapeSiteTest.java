package com.starsleap.townmarket;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Set;
import java.util.List;
import net.minecraft.SharedConstants;
import java.util.Arrays;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** Runs the actual new-save selector on vanilla normal-overworld noise, not hand-picked flat height grids. */
public final class TownLandscapeSiteTest {
    private static final long[] SEEDS = {0, 1, 5910233, -5910233, 7280139842697761397L,
            -423805991017416173L, 8101047852478744681L, -6557819225417836193L,
            8985331266693284140L};

    public static void main(String[] args) throws Exception {
        civicBenchFollowsTheApproaches();
        dryEarthworkIsBounded();
        waterMustBeBroadAndContinuous();
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var lookup = VanillaRegistries.createWorldLookup();
        bindBiomeTags(lookup);
        var overworld = WorldPresets.getNormalOverworld(lookup);
        var generator = (NoiseBasedChunkGenerator) overworld.generator();
        var type = overworld.type().value();
        var height = LevelHeightAccessor.create(type.minY(), type.height());
        var failed = new ArrayList<Long>();
        long[] seeds = args.length == 0 ? SEEDS : Arrays.stream(args).mapToLong(Long::parseLong).toArray();
        for (long seed : seeds) {
            var state = RandomState.create(lookup.lookupOrThrow(Registries.NOISE), seed, generator.generatorSettings().value());
            var origin = generator.getOrigin(state);
            long started = System.nanoTime();
            var site = MarketOutpostStructure.selectLandscapeSite(generator, state, height, seed);
            System.out.printf("Seed %d: %s (%.1fs)%n", seed, site, (System.nanoTime() - started) / 1.0e9);
            if (site == null) {
                failed.add(seed);
                continue;
            }
            var center = site.origin();
            require(TownTerritory.distanceTo(center.getX(), center.getZ(), site.extent(),
                    origin.getMinBlockX() + 8, origin.getMinBlockZ() + 8) >= 4128, "spawn clearance", seed);
            int size = 2 * site.extent() + 1;
            require(size >= 1900 && size <= 2500, "adaptive footprint", seed);
            var bench = TownLandform.civicBench((x, z) -> generator.getFirstOccupiedHeight(x, z,
                    Heightmap.Types.WORLD_SURFACE_WG, height, state), center.getX(), center.getZ(),
                    generator.getSeaLevel(), height.getMaxY() - 96);
            require(bench != null && bench.floor() == center.getY(), "survey and builder share civic grade", seed);
        }
        if (!failed.isEmpty()) throw new AssertionError("No buildable town for normal-overworld seeds " + List.copyOf(failed));
        System.out.println("Vanilla new-save landscape survey: " + seeds.length + " / " + seeds.length);
    }

    static void bindBiomeTags(net.minecraft.core.HolderLookup.Provider lookup) throws ReflectiveOperationException {
        // The data-generation lookup does not bind vanilla datapack tags.
        var bind = Holder.Reference.class.getDeclaredMethod("bindTags", Collection.class);
        bind.setAccessible(true);
        var ocean = Set.of("frozen_ocean", "ocean", "cold_ocean", "lukewarm_ocean", "warm_ocean",
                "deep_frozen_ocean", "deep_cold_ocean", "deep_ocean", "deep_lukewarm_ocean");
        for (var biome : lookup.lookupOrThrow(Registries.BIOME).listElements().toList()) {
            bind.invoke(biome, ocean.contains(biome.key().identifier().getPath())
                    ? List.of(BiomeTags.IS_OCEAN) : List.of());
        }
    }

    private static void civicBenchFollowsTheApproaches() {
        var upland = TownLandform.civicBench((x, z) -> 151, 0, 0, 63, 220);
        require(upland != null && upland.floor() == 151, "a high plateau keeps its local elevation", 0);
        var bowl = TownLandform.civicBench((x, z) -> Math.abs(x) <= 74 && z <= 82 ? 80 : 96,
                0, 0, 63, 220);
        require(bowl != null && bowl.floor() >= 86 && bowl.floor() <= 90,
                "a low center cannot bury the civic district below the higher exits", 0);
        require(TownLandform.civicBench((x, z) -> Math.abs(x) > 100 ? 115 : 83, 0, 0, 63, 220) == null,
                "a site with incompatible approach elevations is rejected", 0);
    }

    private static void dryEarthworkIsBounded() {
        var hillside = TownLandform.civicBench((x, z) -> 83 + Math.floorDiv(x, 14), 0, 0, 63, 220);
        require(hillside != null && hillside.floor() >= 76 && hillside.floor() <= 86, "gentle hillside receives a bench", 0);
        require(TownLandform.civicBench((x, z) -> 120 + x, 0, 0, 63, 220) == null, "cliff is not flattened", 0);
        require(TownLandform.civicBench((x, z) -> x < -50 ? 62 : 79, 0, 0, 63, 220) == null, "civic fill does not erase shoreline", 0);
        for (int i = 0; i < 44; i++) {
            require(TownLandform.civicWeight(TownLandform.CIVIC_X + i, 0)
                    >= TownLandform.civicWeight(TownLandform.CIVIC_X + i + 1, 0), "monotonic civic shoulder", 0);
        }
        require(TownLandform.civicWeight(TownLandform.CIVIC_X, 0) == 1.0
                && TownLandform.civicWeight(TownLandform.CIVIC_X + 44, 0) == 0.0, "shoulder joins original terrain", 0);
    }

    private static void waterMustBeBroadAndContinuous() {
        require(TownWaterReach.openLake((d, w) -> Math.abs(w) <= 40 ? 7 : 0, 46, 6), "large navigable lake", 0);
        require(!TownWaterReach.openLake((d, w) -> Math.abs(w) < 12 ? 12 : 0, 46, 6), "narrow river is not a port", 0);
        require(!TownWaterReach.openLake((d, w) -> d <= 90 ? 12 : 0, 46, 6), "deep puddle is not a port", 0);
        require(!TownWaterReach.openLake((d, w) -> 2, 46, 6), "shallow sheet is not a port", 0);
        require(!TownWaterReach.navigable((d, w) -> d == 57 ? 0 : 8, 26, 86, 1), "sandbar breaks gate lane", 0);
    }

    private static void require(boolean pass, String reason, long seed) {
        if (!pass) throw new AssertionError(reason + " (seed " + seed + ")");
    }
}
