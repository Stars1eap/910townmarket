package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

final class MarketOutpostWorldgen {
    private static final int SOURCE_LOAD_RADIUS = 1;
    private static final ResourceKey<Structure> STRUCTURE_KEY = ResourceKey.create(
            Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "market_town")
    );
    private static final Map<
            ResourceKey<Level>,
            CompletableFuture<BlockPos>
            > LOCATING = new ConcurrentHashMap<>();

    private MarketOutpostWorldgen() {
    }

    static void reset() {
        LOCATING.clear();
    }

    static CompletableFuture<BlockPos> locate(ServerLevel level) {
        synchronized (LOCATING) {
            ResourceKey<Level> dimension = level.dimension();
            CompletableFuture<BlockPos> existing = LOCATING.get(dimension);
            if (existing != null) {
                return existing;
            }
            CompletableFuture<BlockPos> created = startLocate(level);
            LOCATING.put(dimension, created);
            created.whenComplete((ignored, error) -> LOCATING.remove(dimension, created));
            return created;
        }
    }

    static void recover(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (level == null) {
            return;
        }
        locate(level).whenComplete((origin, error) -> server.execute(() -> {
            if (error != null) {
                TownMarketMod.LOGGER.error(
                        "Failed to recover the 910 worldgen town",
                        error
                );
                return;
            }
            if (origin == null) {
                return;
            }
            if (MarketOutpostDecorations.isMaterialized(level, origin)) {
                MarketOutpostDecorations.setTownSpawn(level, origin);
                MarketOutpostDecorations.enqueueRepair(level, origin);
            } else {
                TownMarketMod.LOGGER.info(
                        "910 town structure is present at {} and will be generated with its chunks",
                        origin
                );
            }
        }));
    }

    private static CompletableFuture<BlockPos> startLocate(ServerLevel level) {
        CompletableFuture<BlockPos> result = new CompletableFuture<>();
        level.getServer().execute(() -> {
            ChunkPos dimensionOrigin;
            try {
                dimensionOrigin = level.getChunkSource()
                        .getGeneratorState()
                        .getDimensionOrigin();
            } catch (RuntimeException exception) {
                result.completeExceptionally(exception);
                return;
            }

            ChunkPos sourceChunk = new ChunkPos(
                    dimensionOrigin.x(),
                    dimensionOrigin.z()
            );
            CompletableFuture<?> load;
            try {
                load = level.getChunkSource().addTicketAndLoadWithRadius(
                        TicketType.PLAYER_LOADING,
                        sourceChunk,
                        SOURCE_LOAD_RADIUS
                );
            } catch (RuntimeException exception) {
                result.completeExceptionally(exception);
                return;
            }

            load.whenComplete((ignored, error) -> level.getServer().execute(() -> {
                BlockPos townOrigin = null;
                try {
                    if (error != null) {
                        result.completeExceptionally(error);
                        return;
                    }
                    townOrigin = readTownOrigin(level, sourceChunk);
                } catch (RuntimeException exception) {
                    result.completeExceptionally(exception);
                    return;
                } finally {
                    try {
                        level.getChunkSource().removeTicketWithRadius(
                                TicketType.PLAYER_LOADING,
                                sourceChunk,
                                SOURCE_LOAD_RADIUS
                        );
                    } catch (RuntimeException exception) {
                        TownMarketMod.LOGGER.warn(
                                "Failed to release 910 worldgen source ticket at {}",
                                sourceChunk,
                                exception
                        );
                    }
                }
                if (townOrigin != null) {
                    TownMarketMod.LOGGER.info(
                            "Resolved 910 worldgen town {} from source chunk {}",
                            townOrigin,
                            sourceChunk
                    );
                }
                result.complete(townOrigin);
            }));
        });
        return result;
    }

    private static BlockPos readTownOrigin(ServerLevel level, ChunkPos sourceChunk) {
        HolderGetter<Structure> structures = level.registryAccess()
                .lookupOrThrow(Registries.STRUCTURE);
        Holder<Structure> structure = structures.get(STRUCTURE_KEY).orElse(null);
        if (structure == null) {
            return null;
        }

        LevelChunk chunk = level.getChunkSource().getChunkNow(
                sourceChunk.x(),
                sourceChunk.z()
        );
        if (chunk == null) {
            return null;
        }

        StructureStart start = level.structureManager().getStartForStructure(
                structure.value(),
                chunk
        );
        if (start == null || !start.isValid()) {
            return null;
        }

        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof MarketOutpostPiece townPiece) {
                return townPiece.townOrigin();
            }
        }
        return null;
    }
}
