package com.starsleap.townmarket;

import com.mojang.serialization.MapCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

final class MarketTownPlacement implements StructurePlacement {
    static final MapCodec<MarketTownPlacement> CODEC = MapCodec.unit(MarketTownPlacement::new);
    private static final int TILE_CHUNKS = 8;
    private static final Map<RandomState, Boolean> TILED_WORLDS =
            Collections.synchronizedMap(new WeakHashMap<>());

    static void prepare(ServerLevel level) {
        if (!Level.OVERWORLD.equals(level.dimension())) {
            return;
        }
        var marker = level.getServer().getWorldPath(LevelResource.ROOT)
                .resolve("data").resolve("townmarket910").resolve("compact-town-layout");
        // Record the layout before spawn generation. Older worlds can keep their
        // existing structure starts without growing a second town in new chunks.
        if (!Files.isRegularFile(marker) && !level.getServer().getWorldData().overworldData().isInitialized()) {
            try {
                AtomicFiles.writeString(marker, "2\n", false);
            } catch (IOException error) {
                throw new IllegalStateException("Could not record the 910 town layout for this world", error);
            }
        }
        if (Files.isRegularFile(marker)) {
            try {
                TILED_WORLDS.put(level.getChunkSource().randomState(), "2".equals(Files.readString(marker).strip()));
            } catch (IOException error) {
                throw new IllegalStateException("Could not read the 910 town layout for this world", error);
            }
        }
    }

    @Override
    public boolean isStructureChunk(ChunkGeneratorStructureState state, int sourceX, int sourceZ) {
        return TILED_WORLDS.containsKey(state.randomState())
                && isTileStart(state.getDimensionOrigin(), new ChunkPos(sourceX, sourceZ));
    }

    static boolean usesExpandedDistricts(RandomState state) {
        return Boolean.TRUE.equals(TILED_WORLDS.get(state));
    }

    static boolean isTileStart(ChunkPos center, ChunkPos source) {
        return isTileAxis(source.x() - center.x()) && isTileAxis(source.z() - center.z());
    }

    private static boolean isTileAxis(int offset) {
        return Math.abs(offset) <= 5 * TILE_CHUNKS && offset % TILE_CHUNKS == 0;
    }

    // Vanilla resolves references up to eight chunks from a start. Each start
    // owns a disjoint tile, with its most distant chunk only four chunks away.
    static BoundingBox tileBounds(ChunkPos source, int minY, int maxY) {
        int radius = TILE_CHUNKS * 16 / 2;
        int x = source.getMinBlockX();
        int z = source.getMinBlockZ();
        return new BoundingBox(x - radius, minY, z - radius,
                x + radius - 1, maxY, z + radius - 1);
    }

    @Override
    public MapCodec<MarketTownPlacement> codec() {
        return CODEC;
    }
}
