package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Creates one automatic starter town when a world first starts. This is world
 * bootstrap infrastructure, not an administrator command: players never need
 * to create the town themselves. The town coordinate is persisted only after
 * the complete building area has loaded and materialization has succeeded.
 */
final class StarterTownGenerator {
    private static final int LOAD_RADIUS = 6;
    private static final int MIN_RADIUS = 144;
    private static final int MAX_RADIUS = 1024;
    private static final int RADIUS_STEP = 64;
    private static final int DIRECTIONS = 16;
    private static final Map<ResourceKey<Level>, StarterRun> RUNS = new HashMap<>();

    private StarterTownGenerator() {
    }

    static void initialize(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (hasRecordedTown(level)) {
            return;
        }
        StarterRun run = new StarterRun(level);
        RUNS.put(level.dimension(), run);
        server.execute(() -> {
            StarterSite site = findSite(level, level.getRespawnData().pos());
            if (site == null) {
                fail(run, "No dry starter-town site was found");
                return;
            }
            ChunkPos chunk = new ChunkPos(
                    site.pos().getX() >> 4,
                    site.pos().getZ() >> 4
            );
            CompletableFuture<?> load;
            try {
                load = level.getChunkSource().addTicketAndLoadWithRadius(
                        TicketType.PLAYER_LOADING,
                        chunk,
                        LOAD_RADIUS
                );
            } catch (RuntimeException exception) {
                TownMarketMod.LOGGER.error(
                        "Could not start automatic starter-town area load at {}",
                        site.pos(),
                        exception
                );
                fail(run, "Starter-town area load could not start");
                return;
            }
            TownMarketMod.LOGGER.info(
                    "Preparing automatic starter 910 town at {} "
                            + "(height variation {})",
                    site.pos(),
                    site.heightDifference()
            );
            load.whenComplete((ignored, error) -> server.execute(() -> {
                try {
                    if (run.cancelled) {
                        return;
                    }
                    if (error != null) {
                        TownMarketMod.LOGGER.error(
                                "Failed to load automatic starter-town area at {}",
                                site.pos(),
                                error
                        );
                        complete(run, null);
                        return;
                    }
                    MarketOutpostDecorations.materialize(level, site.pos());
                    TownMarketMod.LOGGER.info(
                            "Automatic starter 910 town ready at {}",
                            site.pos()
                    );
                    complete(run, site.pos());
                } catch (RuntimeException exception) {
                    TownMarketMod.LOGGER.error(
                            "Failed to generate automatic starter 910 town at {}",
                            site.pos(),
                            exception
                    );
                    complete(run, null);
                } finally {
                    level.getChunkSource().removeTicketWithRadius(
                            TicketType.PLAYER_LOADING,
                            chunk,
                            LOAD_RADIUS
                    );
                }
            }));
        });
    }

    static boolean isPreparing(ServerLevel level) {
        StarterRun run = RUNS.get(level.dimension());
        return run != null && !run.completed && !run.cancelled;
    }

    static void whenReady(ServerLevel level, Consumer<BlockPos> callback) {
        StarterRun run = RUNS.get(level.dimension());
        if (run == null || run.completed || run.cancelled) {
            callback.accept(null);
            return;
        }
        run.waiters.add(callback);
    }

    static void stop() {
        for (StarterRun run : RUNS.values()) {
            run.cancelled = true;
            run.waiters.clear();
        }
        RUNS.clear();
    }

    private static StarterSite findSite(ServerLevel level, BlockPos spawn) {
        var generator = level.getChunkSource().getGenerator();
        var randomState = level.getChunkSource().randomState();
        int angleOffset = Math.floorMod((int) (level.getSeed() >>> 32), DIRECTIONS);
        StarterSite best = null;
        for (int radius = MIN_RADIUS;
             radius <= MAX_RADIUS;
             radius += RADIUS_STEP) {
            for (int step = 0; step < DIRECTIONS; step++) {
                double angle = Math.PI * 2.0
                        * (step + angleOffset / (double) DIRECTIONS)
                        / DIRECTIONS;
                int centerX = spawn.getX()
                        + (int) Math.round(Math.cos(angle) * radius);
                int centerZ = spawn.getZ()
                        + (int) Math.round(Math.sin(angle) * radius);
                int min = Integer.MAX_VALUE;
                int max = Integer.MIN_VALUE;
                for (int dx = -64; dx <= 64; dx += 32) {
                    for (int dz = -64; dz <= 64; dz += 32) {
                        int height = generator.getFirstOccupiedHeight(
                                centerX + dx,
                                centerZ + dz,
                                Heightmap.Types.WORLD_SURFACE_WG,
                                level,
                                randomState
                        );
                        min = Math.min(min, height);
                        max = Math.max(max, height);
                    }
                }
                int difference = max - min;
                if (best != null && difference >= best.heightDifference()) {
                    continue;
                }
                if (!isDry(
                        generator,
                        randomState,
                        level,
                        centerX,
                        centerZ
                ) || !isDry(
                        generator,
                        randomState,
                        level,
                        centerX - 64,
                        centerZ - 64
                ) || !isDry(
                        generator,
                        randomState,
                        level,
                        centerX + 64,
                        centerZ - 64
                ) || !isDry(
                        generator,
                        randomState,
                        level,
                        centerX - 64,
                        centerZ + 64
                ) || !isDry(
                        generator,
                        randomState,
                        level,
                        centerX + 64,
                        centerZ + 64
                )) {
                    continue;
                }
                best = new StarterSite(
                        new BlockPos(centerX, (min + max) / 2, centerZ),
                        difference
                );
            }
        }
        return best;
    }

    private static boolean isDry(
            net.minecraft.world.level.chunk.ChunkGenerator generator,
            net.minecraft.world.level.levelgen.RandomState randomState,
            ServerLevel level,
            int x,
            int z
    ) {
        int height = generator.getFirstOccupiedHeight(
                x,
                z,
                Heightmap.Types.WORLD_SURFACE_WG,
                level,
                randomState
        );
        if (height <= level.getMinY() + 4) {
            return false;
        }
        NoiseColumn column = generator.getBaseColumn(
                x,
                z,
                level,
                randomState
        );
        return column.getBlock(height - 1).getFluidState().isEmpty()
                && column.getBlock(height).getFluidState().isEmpty();
    }

    private static boolean hasRecordedTown(ServerLevel level) {
        String prefix = level.dimension().identifier() + "|";
        return TownMarketMod.teamStore().marketStalls.stream()
                .anyMatch(value -> value.startsWith(prefix));
    }

    private static void fail(StarterRun run, String message) {
        TownMarketMod.LOGGER.error(message);
        complete(run, null);
    }

    private static void complete(StarterRun run, BlockPos site) {
        if (run.completed || run.cancelled) {
            return;
        }
        run.completed = true;
        RUNS.remove(run.level.dimension(), run);
        for (Consumer<BlockPos> waiter : java.util.List.copyOf(run.waiters)) {
            try {
                waiter.accept(site);
            } catch (RuntimeException exception) {
                TownMarketMod.LOGGER.error(
                        "Starter-town completion callback failed",
                        exception
                );
            }
        }
        run.waiters.clear();
    }

    private record StarterSite(BlockPos pos, int heightDifference) {
    }

    private static final class StarterRun {
        private final ServerLevel level;
        private final java.util.List<Consumer<BlockPos>> waiters =
                new java.util.ArrayList<>();
        private boolean completed;
        private boolean cancelled;

        private StarterRun(ServerLevel level) {
            this.level = level;
        }
    }
}
