package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Structure generation runs on chunk worker threads. Entity spawning, block
 * entity updates and neighbour chunk access must be deferred until those chunks
 * are fully available on the server thread.
 */
final class MarketOutpostDecorations {
    private static final Map<OutpostKey, PendingOutpost> PENDING = new ConcurrentHashMap<>();
    private static final int MAX_DECORATIONS_PER_TICK = 2;
    private static MinecraftServer currentServer;

    private MarketOutpostDecorations() {
    }

    static void enqueue(ServerLevel level, BlockPos origin) {
        BlockPos immutable = origin.immutable();
        OutpostKey key = new OutpostKey(level.dimension(), immutable);
        if (PENDING.putIfAbsent(key, new PendingOutpost(key, immutable)) == null) {
            TownMarketMod.LOGGER.info(
                    "Queued 910 outpost decoration after chunk generation at {}",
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
                if (isCenterChunkLoaded(level, pending.origin())) {
                    // Register the town and teleport anchor as soon as its center
                    // exists. Full banner/chest decoration still waits for the
                    // complete footprint, but the town no longer disappears from
                    // the admin list while outer chunks are unloaded.
                    TownNpcLoader.register(level, pending.origin());
                    VillageMarketStall.rememberPlacement(level, pending.origin());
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

    private record PendingOutpost(OutpostKey key, BlockPos origin) {
    }
}
