package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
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
    private static final Map<ServerLevel, CompletableFuture<BlockPos>> LOCATING = new ConcurrentHashMap<>();
    private static final Map<ServerLevel, MarketOutpostPiece> RESOLVED = new ConcurrentHashMap<>();
    private static final Map<ChunkLoad, CompletableFuture<Void>> LOADING = new ConcurrentHashMap<>();

    private MarketOutpostWorldgen() {
    }

    static void reset() {
        LOCATING.clear();
        RESOLVED.clear();
        LOADING.clear();
    }

    static BlockPos resolvedOrigin(ServerLevel level) {
        MarketOutpostPiece piece = RESOLVED.get(level);
        return piece == null ? null : piece.townOrigin();
    }

    static boolean isCompact(ServerLevel level) {
        MarketOutpostPiece piece = RESOLVED.get(level);
        return piece != null && piece.isCompact();
    }

    static MarketTownHeightGrid compactTerrain(ServerLevel level) {
        MarketOutpostPiece piece = RESOLVED.get(level);
        return piece != null && piece.isCompact() ? piece.heights() : null;
    }

    static boolean hasLegacyTown(ServerLevel level) {
        MarketOutpostPiece piece = RESOLVED.get(level);
        return piece != null && !piece.isCompact();
    }

    static CompletableFuture<BlockPos> locate(ServerLevel level) {
        synchronized (LOCATING) {
            CompletableFuture<BlockPos> existing = LOCATING.get(level);
            if (existing != null) {
                return existing;
            }
            ChunkPos source = MarketTownPlacement.sourceChunk(level.getChunkSource().randomState(),
                    level.getChunkSource().getGeneratorState().getDimensionOrigin());
            if (source == null) return CompletableFuture.completedFuture(null);
            CompletableFuture<BlockPos> created = loadChunks(level, source, SOURCE_LOAD_RADIUS)
                    .thenCompose(ignored -> {
                        MarketOutpostPiece piece = readTownPiece(level, source);
                        if (piece == null) {
                            return CompletableFuture.completedFuture(null);
                        }
                        if (!piece.isCompact()) {
                            RESOLVED.put(level, piece);
                        }
                        BlockPos origin = piece.townOrigin();
                        return loadChunks(level, ChunkPos.containing(origin), 0).thenApply(loaded -> {
                            if (!MarketOutpostDecorations.isMaterialized(level, origin)) {
                                return null;
                            }
                            RESOLVED.put(level, piece);
                            return origin;
                        });
                    });
            LOCATING.put(level, created);
            created.whenComplete((origin, error) -> LOCATING.remove(level, created));
            return created;
        }
    }

    static void recover(MinecraftServer server) {
        ServerLevel level = server.overworld();
        locate(level).whenComplete((origin, error) -> server.execute(() -> {
            if (error != null) {
                TownMarketMod.LOGGER.error("Failed to recover the 910 worldgen town", error);
                return;
            }
            if (origin == null) {
                return;
            }
            TownMarketMod.LOGGER.info("Resolved 910 worldgen town {} from source chunk {}",
                    origin, MarketTownPlacement.sourceChunk(level.getChunkSource().randomState(),
                            level.getChunkSource().getGeneratorState().getDimensionOrigin()));
            TownNpcLoader.register(level, origin);
            if (MarketTownPlacement.usesLandscape(level.getChunkSource().randomState())) {
                VillageMarketStall.rememberPlacement(level, origin);
                return;
            }
            if (VillageMarketStall.isRecorded(level, origin)) {
                return;
            }
            BlockPos approach = MarketOutpostDecorations.northApproach(level, origin);
            loadChunks(level, ChunkPos.containing(approach), 1).whenComplete((loaded, loadError) -> {
                if (loadError == null && !VillageMarketStall.isRecorded(level, origin)) {
                    MarketOutpostDecorations.setTownSpawn(level, origin);
                    VillageMarketStall.rememberPlacement(level, origin);
                } else if (loadError != null) {
                    TownMarketMod.LOGGER.warn("Failed to prepare the 910 town spawn at {}", approach, loadError);
                    VillageMarketStall.rememberPlacement(level, origin);
                }
            });
        }));
    }

    static CompletableFuture<Void> loadChunks(ServerLevel level, ChunkPos chunk, int radius) {
        ChunkLoad key = new ChunkLoad(level, chunk, radius);
        CompletableFuture<Void> future = new CompletableFuture<>();
        CompletableFuture<Void> pending = LOADING.putIfAbsent(key, future);
        if (pending != null) {
            return pending;
        }
        level.getServer().execute(() -> {
            try {
                level.getChunkSource().addTicketAndLoadWithRadius(TicketType.PLAYER_LOADING, chunk, radius)
                        .whenComplete((result, error) -> level.getServer().execute(() -> {
                            try {
                                if (error != null) {
                                    future.completeExceptionally(error);
                                } else if (result instanceof ChunkResult<?> loaded && !loaded.isSuccess()) {
                                    future.completeExceptionally(new IllegalStateException(loaded.getError()));
                                } else {
                                    future.complete(null);
                                }
                            } finally {
                                level.getChunkSource().removeTicketWithRadius(TicketType.PLAYER_LOADING, chunk, radius);
                                LOADING.remove(key, future);
                            }
                        }));
            } catch (RuntimeException error) {
                LOADING.remove(key, future);
                level.getChunkSource().removeTicketWithRadius(TicketType.PLAYER_LOADING, chunk, radius);
                future.completeExceptionally(error);
            }
        });
        return future;
    }

    private record ChunkLoad(ServerLevel level, ChunkPos chunk, int radius) {
    }

    private static MarketOutpostPiece readTownPiece(ServerLevel level, ChunkPos sourceChunk) {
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
                return townPiece;
            }
        }
        return null;
    }
}
