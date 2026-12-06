package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Structure generation runs on chunk worker threads. Entity spawning, block
 * entity updates and neighbour chunk access must be deferred until those chunks
 * are fully available on the server thread.
 */
final class MarketOutpostDecorations {
    private static final Map<OutpostKey, PendingOutpost> PENDING = new ConcurrentHashMap<>();
    private static final int MAX_DECORATIONS_PER_TICK = 2;
    private static final int LOAD_RADIUS = 6;
    private static MinecraftServer currentServer;

    private MarketOutpostDecorations() {
    }

    static void reset() {
        PENDING.clear();
        currentServer = null;
    }

    static void enqueueGeneration(ServerLevel level, BlockPos origin) {
        enqueue(level, origin, true);
    }

    static void enqueueRepair(ServerLevel level, BlockPos origin) {
        enqueue(level, origin, false);
    }

    static BlockPos findPendingBuildNear(
            ServerLevel level,
            BlockPos near,
            double maxDistanceSqr
    ) {
        BlockPos best = null;
        double bestDistance = maxDistanceSqr;
        for (PendingOutpost pending : PENDING.values()) {
            if (!pending.build
                    || pending.loadFailed
                    || !pending.key().dimension().equals(level.dimension())) {
                continue;
            }
            double dx = pending.origin().getX() + 0.5 - near.getX();
            double dz = pending.origin().getZ() + 0.5 - near.getZ();
            double distance = dx * dx + dz * dz;
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = pending.origin();
            }
        }
        return best;
    }

    static void whenMaterialized(
            ServerLevel level,
            BlockPos origin,
            Consumer<BlockPos> callback
    ) {
        OutpostKey key = new OutpostKey(level.dimension(), origin.immutable());
        PendingOutpost pending = PENDING.get(key);
        if (pending == null || !pending.build) {
            callback.accept(origin.immutable());
            return;
        }
        pending.waiters.add(callback);
    }

    private static void enqueue(ServerLevel level, BlockPos origin, boolean build) {
        BlockPos immutable = origin.immutable();
        OutpostKey key = new OutpostKey(level.dimension(), immutable);
        if (PENDING.putIfAbsent(
                key,
                new PendingOutpost(key, immutable, build)
        ) == null) {
            TownMarketMod.LOGGER.info(
                    "Queued 910 outpost {} after chunk generation at {}",
                    build ? "materialization" : "repair",
                    immutable
            );
        }
    }

    static void tick(MinecraftServer server) {
        if (currentServer != server) {
            if (currentServer != null) {
                PENDING.clear();
            }
            currentServer = server;
        }
        int processed = 0;
        for (ServerLevel level : server.getAllLevels()) {
            for (PendingOutpost pending : PENDING.values()) {
                if (processed >= MAX_DECORATIONS_PER_TICK) {
                    return;
                }
                if (!pending.key().dimension().equals(level.dimension())) {
                    continue;
                }
                if (!pending.build && isCenterChunkLoaded(level, pending.origin())) {
                    // Register the town and teleport anchor as soon as its center
                    // exists. Full banner/chest decoration still waits for the
                    // complete footprint, but the town no longer disappears from
                    // the admin list while outer chunks are unloaded.
                    TownNpcLoader.register(level, pending.origin());
                    VillageMarketStall.rememberPlacement(level, pending.origin());
                }
                if (pending.build) {
                    if (pending.loading || pending.loadFailed) {
                        continue;
                    }
                    pending.loading = true;
                    startBuildLoad(level, pending);
                    processed++;
                    continue;
                }
                if (!isDecorationAreaLoaded(level, pending.origin())) {
                    continue;
                }
                PENDING.remove(pending.key(), pending);
                try {
                    repair(level, pending.origin());
                    TownMarketMod.LOGGER.info(
                            "Decorated generated 910 outpost at {}",
                            pending.origin()
                    );
                } catch (RuntimeException exception) {
                    TownMarketMod.LOGGER.error(
                            "Failed to decorate generated 910 outpost at {}",
                            pending.origin(),
                            exception
                    );
                }
                processed++;
            }
        }
    }

    private static void startBuildLoad(ServerLevel level, PendingOutpost pending) {
        ChunkPos chunk = new ChunkPos(
                pending.origin().getX() >> 4,
                pending.origin().getZ() >> 4
        );
        java.util.concurrent.CompletableFuture<?> load;
        try {
            load = level.getChunkSource().addTicketAndLoadWithRadius(
                    TicketType.PLAYER_LOADING,
                    chunk,
                    LOAD_RADIUS
            );
        } catch (RuntimeException exception) {
            pending.loadFailed = true;
            pending.loading = false;
            TownMarketMod.LOGGER.error(
                    "Failed to start the full 910 outpost area load at {}",
                    pending.origin(),
                    exception
            );
            completePending(pending, null);
            return;
        }
        load.whenComplete((ignored, error) -> level.getServer().execute(() -> {
            try {
                if (error == null) {
                    materialize(level, pending.origin());
                    completePending(pending, pending.origin());
                } else {
                    pending.loadFailed = true;
                    TownMarketMod.LOGGER.error(
                            "Failed to load the full 910 outpost area at {}",
                            pending.origin(),
                            error
                    );
                    completePending(pending, null);
                }
            } catch (RuntimeException exception) {
                pending.loadFailed = true;
                TownMarketMod.LOGGER.error(
                        "Failed to materialize natural 910 outpost at {}",
                        pending.origin(),
                        exception
                );
                completePending(pending, null);
            } finally {
                level.getChunkSource().removeTicketWithRadius(
                        TicketType.PLAYER_LOADING,
                        chunk,
                        LOAD_RADIUS
                );
                pending.loading = false;
            }
        }));
    }

    private static void completePending(
            PendingOutpost pending,
            BlockPos origin
    ) {
        PENDING.remove(pending.key(), pending);
        for (Consumer<BlockPos> waiter : List.copyOf(pending.waiters)) {
            try {
                waiter.accept(origin);
            } catch (RuntimeException exception) {
                TownMarketMod.LOGGER.error(
                        "910 pending-town completion callback failed",
                        exception
                );
            }
        }
        pending.waiters.clear();
    }

    static void materialize(ServerLevel level, BlockPos origin) {
        TownMarketTownBuilder.build(
                origin,
                RandomSource.create(
                        origin.asLong() ^ level.getSeed()
                ),
                (pos, state) -> level.setBlock(pos, state, 2),
                new net.minecraft.world.level.levelgen.structure.BoundingBox(
                        origin.getX() - 94,
                        origin.getY() - 22,
                        origin.getZ() - 94,
                        origin.getX() + 94,
                        origin.getY() + 40,
                        origin.getZ() + 94
                ),
                (x, z) -> level.getHeight(
                        Heightmap.Types.WORLD_SURFACE,
                        x,
                        z
                ) - 1,
                TownMarketTownBuilder.templatePlacer(level)
        );
        repair(level, origin);
        TownMarketMod.LOGGER.info(
                "Materialized natural 910 outpost at {}",
                origin
        );
    }

    static boolean isMaterialized(ServerLevel level, BlockPos origin) {
        for (int dy = -8; dy <= 8; dy++) {
            boolean marketCrate = level.getBlockState(
                    origin.offset(0, dy, -12)
            ).is(ModBlocks.MARKET_CRATE.get());
            boolean stockChest = level.getBlockState(
                    origin.offset(-18, dy, 0)
            ).is(ModBlocks.MARKET_STOCK_CHEST.get());
            if (marketCrate && stockChest) {
                return true;
            }
        }
        return false;
    }

    private static boolean isCenterChunkLoaded(ServerLevel level, BlockPos origin) {
        return level.getChunkSource().getChunkNow(origin.getX() >> 4, origin.getZ() >> 4) != null;
    }

    private static boolean isDecorationAreaLoaded(ServerLevel level, BlockPos origin) {
        int[][] corners = {
                {-90, -90}, {90, -90}, {-90, 90}, {90, 90}
        };
        for (int[] corner : corners) {
            int chunkX = (origin.getX() + corner[0]) >> 4;
            int chunkZ = (origin.getZ() + corner[1]) >> 4;
            LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
            if (chunk == null) {
                return false;
            }
        }
        return true;
    }

    static void repair(ServerLevel level, BlockPos origin) {
        TownMarketTownBuilder.decorateBanners(level, origin);
        TownMarketTownBuilder.populateChests(level, origin);
        VillageMarketStall.rememberPlacement(level, origin);
        TownNpcLoader.register(level, origin);
    }

    private record OutpostKey(ResourceKey<Level> dimension, BlockPos origin) {
    }

    private static final class PendingOutpost {
        private final OutpostKey key;
        private final BlockPos origin;
        private final boolean build;
        private boolean loading;
        private boolean loadFailed;
        private final List<Consumer<BlockPos>> waiters = new ArrayList<>();

        private PendingOutpost(OutpostKey key, BlockPos origin, boolean build) {
            this.key = key;
            this.origin = origin;
            this.build = build;
        }

        private OutpostKey key() {
            return key;
        }

        private BlockPos origin() {
            return origin;
        }
    }
}
