package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Creates one terrain-fitted starter town before play begins. Only blocks and
 * the saved town coordinate are prepared here; NPC entities are activated by
 * TownNpcLoader after a player reaches the town.
 */
final class TownBootstrap {
    private static final int COARSE_LOAD_RADIUS = 3;
    private static final int FULL_LOAD_RADIUS = 6;
    private static final int MIN_SITE_RADIUS = 144;
    private static final int MAX_SITE_RADIUS = 240;
    private static final int SITE_RADIUS_STEP = 32;
    private static final int SITE_DIRECTIONS = 32;
    private static final int[] HEIGHT_DIFFERENCE_LIMITS = {5, 8, 10};
    private static final Map<ResourceKey<Level>, BootstrapRun> RUNS = new HashMap<>();

    private TownBootstrap() {
    }

    static void initialize(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (hasRecordedTown(level)) {
            TownMarketMod.LOGGER.info(
                    "910 starter town already registered in {}",
                    level.dimension().identifier()
            );
            return;
        }
        BootstrapRun run = new BootstrapRun(level);
        RUNS.put(level.dimension(), run);
        BlockPos spawn = level.getRespawnData().pos();
        List<BlockPos> candidates = candidateCenters(spawn, level.getSeed());
        TownMarketMod.LOGGER.info(
                "Preparing 910 starter town for a new world near {}",
                spawn
        );
        server.execute(() -> tryCoarseCandidate(run, candidates, 0));
    }

    static boolean isPreparing(ServerLevel level) {
        BootstrapRun run = RUNS.get(level.dimension());
        return run != null && !run.completed && !run.cancelled;
    }

    static void whenReady(ServerLevel level, Consumer<BlockPos> callback) {
        BootstrapRun run = RUNS.get(level.dimension());
        if (run == null || run.completed || run.cancelled) {
            callback.accept(null);
            return;
        }
        run.waiters.add(callback);
    }

    static void stop() {
        for (BootstrapRun run : RUNS.values()) {
            run.cancelled = true;
            run.waiters.clear();
        }
        RUNS.clear();
    }

    private static List<BlockPos> candidateCenters(BlockPos spawn, long seed) {
        List<BlockPos> candidates = new ArrayList<>();
        int angleOffset = Math.floorMod((int) (seed >>> 32), SITE_DIRECTIONS);
        for (int radius = MIN_SITE_RADIUS;
             radius <= MAX_SITE_RADIUS;
             radius += SITE_RADIUS_STEP) {
            for (int step = 0; step < SITE_DIRECTIONS; step++) {
                double angle = Math.PI * 2.0
                        * (step + angleOffset / (double) SITE_DIRECTIONS)
                        / SITE_DIRECTIONS;
                candidates.add(new BlockPos(
                        spawn.getX() + (int) Math.round(Math.cos(angle) * radius),
                        spawn.getY(),
                        spawn.getZ() + (int) Math.round(Math.sin(angle) * radius)
                ));
            }
        }
        return candidates;
    }

    private static void tryCoarseCandidate(
            BootstrapRun run,
            List<BlockPos> candidates,
            int index
    ) {
        if (run.cancelled || run.completed) {
            return;
        }
        if (index >= candidates.size()) {
            int previousLimit = run.heightDifferenceLimit();
            if (run.relaxHeightDifferenceLimit()) {
                TownMarketMod.LOGGER.info(
                        "No 910 starter site within {} blocks of height variation; "
                                + "retrying with {}",
                        previousLimit,
                        run.heightDifferenceLimit()
                );
                run.server.execute(
                        () -> tryCoarseCandidate(run, candidates, 0)
                );
                return;
            }
            fail(run, "No dry, gently sloped site was found near world spawn");
            return;
        }
        BlockPos candidate = candidates.get(index);
        ChunkPos chunk = new ChunkPos(
                candidate.getX() >> 4,
                candidate.getZ() >> 4
        );
        CompletableFuture<?> load;
        try {
            load = run.level.getChunkSource().addTicketAndLoadWithRadius(
                    TicketType.PLAYER_LOADING,
                    chunk,
                    COARSE_LOAD_RADIUS
            );
        } catch (RuntimeException exception) {
            TownMarketMod.LOGGER.warn(
                    "Could not start coarse 910 site load at {}",
                    candidate,
                    exception
            );
            run.server.execute(() -> tryCoarseCandidate(run, candidates, index + 1));
            return;
        }
        load.whenComplete((ignored, error) -> run.server.execute(() -> {
            release(run.level, chunk, COARSE_LOAD_RADIUS);
            if (run.cancelled || run.completed) {
                return;
            }
            if (error != null) {
                TownMarketMod.LOGGER.warn(
                        "Coarse 910 site load failed at {}",
                        candidate,
                        error
                );
                tryCoarseCandidate(run, candidates, index + 1);
                return;
            }
            BlockPos coarseSite = validateSite(
                    run.level,
                    candidate,
                    40,
                    20,
                    run.heightDifferenceLimit()
            );
            if (coarseSite == null) {
                tryCoarseCandidate(run, candidates, index + 1);
                return;
            }
            tryFullCandidate(run, candidates, index, coarseSite);
        }));
    }

    private static void tryFullCandidate(
            BootstrapRun run,
            List<BlockPos> candidates,
            int index,
            BlockPos coarseSite
    ) {
        if (run.cancelled || run.completed) {
            return;
        }
        ChunkPos chunk = new ChunkPos(
                coarseSite.getX() >> 4,
                coarseSite.getZ() >> 4
        );
        CompletableFuture<?> load;
        try {
            load = run.level.getChunkSource().addTicketAndLoadWithRadius(
                    TicketType.PLAYER_LOADING,
                    chunk,
                    FULL_LOAD_RADIUS
            );
        } catch (RuntimeException exception) {
            TownMarketMod.LOGGER.warn(
                    "Could not start full 910 site load at {}",
                    coarseSite,
                    exception
            );
            run.server.execute(() -> tryCoarseCandidate(run, candidates, index + 1));
            return;
        }
        load.whenComplete((ignored, error) -> run.server.execute(() -> {
            if (run.cancelled || run.completed) {
                release(run.level, chunk, FULL_LOAD_RADIUS);
                return;
            }
            if (error != null) {
                TownMarketMod.LOGGER.warn(
                        "Full 910 site load failed at {}",
                        coarseSite,
                        error
                );
                release(run.level, chunk, FULL_LOAD_RADIUS);
                tryCoarseCandidate(run, candidates, index + 1);
                return;
            }
            BlockPos site = validateSite(
                    run.level,
                    coarseSite,
                    80,
                    20,
                    run.heightDifferenceLimit()
            );
            if (site == null) {
                release(run.level, chunk, FULL_LOAD_RADIUS);
                tryCoarseCandidate(run, candidates, index + 1);
                return;
            }
            try {
                TownMarketMod.LOGGER.info(
                        "Selected starter 910 town site at {} with a {} block "
                                + "height-variation limit",
                        site,
                        run.heightDifferenceLimit()
                );
                build(run.level, site);
                release(run.level, chunk, FULL_LOAD_RADIUS);
                complete(run, site);
            } catch (RuntimeException exception) {
                release(run.level, chunk, FULL_LOAD_RADIUS);
                TownMarketMod.LOGGER.error(
                        "Failed to build starter 910 town at {}",
                        site,
                        exception
                );
                run.server.execute(
                        () -> tryCoarseCandidate(run, candidates, index + 1)
                );
            }
        }));
    }

    private static BlockPos validateSite(
            ServerLevel level,
            BlockPos center,
            int radius,
            int step,
            int maxHeightDifference
    ) {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int dx = -radius; dx <= radius; dx += step) {
            for (int dz = -radius; dz <= radius; dz += step) {
                Integer surface = terrainSurface(
                        level,
                        center.getX() + dx,
                        center.getZ() + dz
                );
                if (surface == null) {
                    return null;
                }
                min = Math.min(min, surface);
                max = Math.max(max, surface);
                if (max - min > maxHeightDifference) {
                    return null;
                }
            }
        }
        if (min == Integer.MAX_VALUE) {
            return null;
        }
        return new BlockPos(center.getX(), (min + max) / 2, center.getZ());
    }

    private static Integer terrainSurface(ServerLevel level, int x, int z) {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        int bottom = Math.max(level.getMinY() + 2, top - 64);
        for (int y = top - 1; y >= bottom; y--) {
            BlockPos pos = new BlockPos(x, y, z);
            BlockState state = level.getBlockState(pos);
            if (!state.getFluidState().isEmpty()) {
                return null;
            }
            if (state.isAir()
                    || state.canBeReplaced()
                    || state.is(BlockTags.LEAVES)
                    || state.is(BlockTags.LOGS)) {
                continue;
            }
            return y + 1;
        }
        return null;
    }

    private static void build(ServerLevel level, BlockPos site) {
        TownMarketTownBuilder.build(
                site,
                RandomSource.create(site.asLong() ^ level.getSeed()),
                (pos, state) -> level.setBlock(pos, state, 2),
                new BoundingBox(
                        site.getX() - 94,
                        site.getY() - 22,
                        site.getZ() - 94,
                        site.getX() + 94,
                        site.getY() + 40,
                        site.getZ() + 94
                ),
                (x, z) -> level.getHeight(
                        Heightmap.Types.WORLD_SURFACE,
                        x,
                        z
                ) - 1,
                TownMarketTownBuilder.templatePlacer(level)
        );
        VillageMarketStall.rememberPlacement(level, site);
        MarketOutpostDecorations.repair(level, site);
        TownMarketMod.LOGGER.info(
                "Generated starter 910 town at {}; NPCs will activate on arrival",
                site
        );
    }

    private static boolean hasRecordedTown(ServerLevel level) {
        String prefix = level.dimension().identifier() + "|";
        return TownMarketMod.teamStore().marketStalls.stream()
                .anyMatch(value -> value.startsWith(prefix));
    }

    private static void release(ServerLevel level, ChunkPos chunk, int radius) {
        level.getChunkSource().removeTicketWithRadius(
                TicketType.PLAYER_LOADING,
                chunk,
                radius
        );
    }

    private static void fail(BootstrapRun run, String message) {
        TownMarketMod.LOGGER.error(message);
        complete(run, null);
    }

    private static void complete(BootstrapRun run, BlockPos site) {
        if (run.completed || run.cancelled) {
            return;
        }
        run.completed = true;
        RUNS.remove(run.level.dimension(), run);
        for (Consumer<BlockPos> waiter : List.copyOf(run.waiters)) {
            try {
                waiter.accept(site);
            } catch (RuntimeException exception) {
                TownMarketMod.LOGGER.error(
                        "910 starter town completion callback failed",
                        exception
                );
            }
        }
        run.waiters.clear();
    }

    private static final class BootstrapRun {
        private final MinecraftServer server;
        private final ServerLevel level;
        private final List<Consumer<BlockPos>> waiters = new ArrayList<>();
        private int heightDifferenceLimitIndex;
        private boolean completed;
        private boolean cancelled;

        private BootstrapRun(ServerLevel level) {
            this.server = level.getServer();
            this.level = level;
        }

        private int heightDifferenceLimit() {
            return HEIGHT_DIFFERENCE_LIMITS[heightDifferenceLimitIndex];
        }

        private boolean relaxHeightDifferenceLimit() {
            if (heightDifferenceLimitIndex + 1
                    >= HEIGHT_DIFFERENCE_LIMITS.length) {
                return false;
            }
            heightDifferenceLimitIndex++;
            return true;
        }
    }
}
