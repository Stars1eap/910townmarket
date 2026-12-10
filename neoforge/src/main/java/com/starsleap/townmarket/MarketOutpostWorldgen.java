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

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

final class MarketOutpostWorldgen {
    private static final int SOURCE_LOAD_RADIUS = 1;
    private static final ResourceKey<Structure> STRUCTURE_KEY = ResourceKey.create(
            Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "market_town")
    );
    private static final Map<ServerLevel, CompletableFuture<Location>> LOCATING = new ConcurrentHashMap<>();
    private static final Map<ServerLevel, MarketOutpostPiece> RESOLVED = new ConcurrentHashMap<>();
    private static final Map<ChunkLoad, PendingLoad> LOADING = new ConcurrentHashMap<>();
    private static final Set<MinecraftServer> STOPPING = Collections.synchronizedSet(
            Collections.newSetFromMap(new WeakHashMap<>()));

    private MarketOutpostWorldgen() {
    }

    static void reset() {
        LOCATING.clear();
        RESOLVED.clear();
        LOADING.clear();
    }

    static boolean isStopping(MinecraftServer server) {
        return STOPPING.contains(server);
    }

    static void stop(MinecraftServer server) {
        // ServerStoppingEvent precedes the server's final chunk save/unload.
        STOPPING.add(server);
        LOADING.forEach((key, load) -> {
            if (key.level().getServer() == server && LOADING.remove(key, load)) {
                try {
                    release(key, load);
                } finally {
                    load.future.cancel(false);
                }
            }
        });
        LOCATING.keySet().removeIf(level -> level.getServer() == server);
        RESOLVED.keySet().removeIf(level -> level.getServer() == server);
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

    enum LocationStatus { FOUND, STRUCTURES_DISABLED, NO_LAYOUT, NO_SITE, MISSING_START, NOT_MATERIALIZED }

    record Location(LocationStatus status, BlockPos origin) {
        private Location(LocationStatus status) { this(status, null); }
    }

    static LocationStatus missingLayoutStatus(boolean structuresEnabled, boolean hasLayout) {
        if (!structuresEnabled) return LocationStatus.STRUCTURES_DISABLED;
        return hasLayout ? LocationStatus.NO_SITE : LocationStatus.NO_LAYOUT;
    }

    static CompletableFuture<Location> locate(ServerLevel level) {
        synchronized (LOCATING) {
            if (isStopping(level.getServer())) return CompletableFuture.failedFuture(new CancellationException());
            CompletableFuture<Location> existing = LOCATING.get(level);
            if (existing != null) {
                return existing;
            }
            var layout = MarketTownPlacement.activeLayout(level);
            boolean structures = level.getServer().getWorldGenSettings().options().generateStructures();
            ChunkPos source = MarketTownPlacement.sourceChunk(level.getChunkSource().randomState(),
                    level.getChunkSource().getGeneratorState().getDimensionOrigin());
            if (source == null || layout == null) {
                return CompletableFuture.completedFuture(new Location(missingLayoutStatus(structures, layout != null)));
            }
            CompletableFuture<Location> created = loadChunks(level, source, SOURCE_LOAD_RADIUS)
                    .thenCompose(ignored -> {
                        MarketOutpostPiece piece = readTownPiece(level, source);
                        if (piece == null) {
                            return CompletableFuture.completedFuture(new Location(LocationStatus.MISSING_START));
                        }
                        if (!piece.isCompact()) {
                            RESOLVED.put(level, piece);
                        }
                        BlockPos origin = piece.townOrigin();
                        return loadChunks(level, ChunkPos.containing(origin), 0).thenApply(loaded -> {
                            if (isStopping(level.getServer())) throw new CancellationException();
                            if (!MarketOutpostDecorations.isMaterialized(level, origin)) {
                                return new Location(LocationStatus.NOT_MATERIALIZED, origin);
                            }
                            RESOLVED.put(level, piece);
                            return new Location(LocationStatus.FOUND, origin);
                        });
                    });
            LOCATING.put(level, created);
            created.whenComplete((origin, error) -> LOCATING.remove(level, created));
            return created;
        }
    }

    static void recover(MinecraftServer server) {
        ServerLevel level = server.overworld();
        locate(level).whenComplete((location, error) -> server.execute(() -> {
            if (isStopping(server)) return;
            if (error != null) {
                TownMarketMod.LOGGER.error("Failed to recover the 910 worldgen town", error);
                return;
            }
            if (location.status() != LocationStatus.FOUND) {
                if (location.status() == LocationStatus.MISSING_START || location.status() == LocationStatus.NOT_MATERIALIZED) {
                    TownMarketMod.LOGGER.warn("Could not locate the saved 910 town: {}", location);
                }
                return;
            }
            BlockPos origin = location.origin();
            TownMarketMod.LOGGER.info("Resolved 910 worldgen town {} from source chunk {}",
                    origin, MarketTownPlacement.sourceChunk(level.getChunkSource().randomState(),
                            level.getChunkSource().getGeneratorState().getDimensionOrigin()));
            TownNpcLoader.register(level, origin);
            VillageMarketStall.rememberPlacement(level, origin);
        }));
    }

    static CompletableFuture<Void> loadChunks(ServerLevel level, ChunkPos chunk, int radius) {
        MinecraftServer server = level.getServer();
        if (isStopping(server)) return CompletableFuture.failedFuture(new CancellationException());
        ChunkLoad key = new ChunkLoad(level, chunk, radius);
        PendingLoad load = new PendingLoad();
        PendingLoad pending = LOADING.putIfAbsent(key, load);
        if (pending != null) return pending.future;
        server.execute(() -> {
            if (isStopping(server) || LOADING.get(key) != load) {
                LOADING.remove(key, load);
                load.future.cancel(false);
                return;
            }
            try {
                load.ticket = true;
                level.getChunkSource().addTicketAndLoadWithRadius(TicketType.PLAYER_LOADING, chunk, radius)
                        .whenComplete((result, error) -> server.execute(() -> {
                            if (isStopping(server) || LOADING.get(key) != load) return;
                            Throwable failure = error;
                            if (failure == null && result instanceof ChunkResult<?> loaded && !loaded.isSuccess()) {
                                failure = new IllegalStateException(loaded.getError());
                            }
                            finish(key, load, failure);
                        }));
            } catch (RuntimeException error) {
                finish(key, load, error);
            }
        });
        return load.future;
    }

    private static void finish(ChunkLoad key, PendingLoad load, Throwable error) {
        try {
            // Consumers such as the teleport command inspect the loaded terrain inline.
            if (error == null) load.future.complete(null);
            else load.future.completeExceptionally(error);
        } finally {
            if (LOADING.remove(key, load)) release(key, load);
        }
    }

    private static void release(ChunkLoad key, PendingLoad load) {
        if (load.ticket) key.level().getChunkSource().removeTicketWithRadius(
                TicketType.PLAYER_LOADING, key.chunk(), key.radius());
    }

    private static final class PendingLoad {
        final CompletableFuture<Void> future = new CompletableFuture<>();
        boolean ticket; // accessed only on the server thread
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
