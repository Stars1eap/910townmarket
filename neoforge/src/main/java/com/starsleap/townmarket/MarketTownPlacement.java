package com.starsleap.townmarket;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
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
    private static final String REPAIR_LAYOUT = "8";
    private static final String TOWN_HALL_LAYOUT = "7";
    private static final String CIVIC_LAYOUT = "6";
    private static final String WIDE_LANDSCAPE_LAYOUT = "5";
    private static final String OLD_LANDSCAPE_LAYOUT = "4";
    private static final Map<RandomState, Layout> TILED_WORLDS =
            Collections.synchronizedMap(new WeakHashMap<>());

    static void prepare(ServerLevel level) {
        if (!Level.OVERWORLD.equals(level.dimension())) {
            return;
        }
        var marker = level.getServer().getWorldPath(LevelResource.ROOT)
                .resolve("data").resolve("townmarket910").resolve("compact-town-layout");
        RandomState state = level.getChunkSource().randomState();
        try {
            if (!Files.isRegularFile(marker) && !level.getServer().getWorldData().overworldData().isInitialized()) {
                BlockPos site = MarketOutpostStructure.selectLandscapeSite(level);
                String contents = REPAIR_LAYOUT + "\n";
                if (site != null) {
                    contents += site.getX() + " " + site.getY() + " " + site.getZ() + "\n";
                    TownMarketMod.LOGGER.info("Selected the 910 landscape town site at {}", site);
                }
                AtomicFiles.writeString(marker, contents, false);
            }
            if (Files.isRegularFile(marker)) {
                var lines = Files.readAllLines(marker);
                if (!lines.isEmpty()) {
                    String version = lines.getFirst().strip();
                    BlockPos site = null;
                    if (isLandscape(version) && lines.size() > 1) {
                        String[] coordinates = lines.get(1).strip().split(" +");
                        if (coordinates.length != 3) throw new IOException("Invalid town coordinates");
                        site = new BlockPos(Integer.parseInt(coordinates[0]), Integer.parseInt(coordinates[1]),
                                Integer.parseInt(coordinates[2]));
                    }
                    TILED_WORLDS.put(state, new Layout(version, site));
                }
            }
        } catch (IOException | NumberFormatException error) {
            throw new IllegalStateException("Could not load the 910 town layout for this world", error);
        }
    }

    @Override
    public boolean isStructureChunk(ChunkGeneratorStructureState state, int sourceX, int sourceZ) {
        ChunkPos center = sourceChunk(state.randomState(), state.getDimensionOrigin());
        return TILED_WORLDS.containsKey(state.randomState()) && center != null
                && isTileStart(center, new ChunkPos(sourceX, sourceZ), usesWideLandscape(state.randomState()) ? 4 : 3);
    }

    static ChunkPos sourceChunk(RandomState state, ChunkPos vanillaOrigin) {
        if (!usesLandscape(state)) return vanillaOrigin;
        BlockPos site = landscapeSite(state);
        return site == null ? null : ChunkPos.containing(site);
    }

    static BlockPos landscapeSite(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout == null ? null : layout.site();
    }

    static boolean usesLandscape(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && isLandscape(layout.version());
    }

    private static boolean isLandscape(String version) {
        return isWideLandscape(version) || OLD_LANDSCAPE_LAYOUT.equals(version);
    }

    static boolean usesWideLandscape(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && isWideLandscape(layout.version());
    }

    static boolean usesCivicLayout(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && isCivicLayout(layout.version());
    }

    static boolean usesTownHallLayout(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && (TOWN_HALL_LAYOUT.equals(layout.version()) || REPAIR_LAYOUT.equals(layout.version()));
    }

    static boolean usesRepairLayout(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && REPAIR_LAYOUT.equals(layout.version());
    }

    private static boolean isCivicLayout(String version) {
        return CIVIC_LAYOUT.equals(version) || TOWN_HALL_LAYOUT.equals(version) || REPAIR_LAYOUT.equals(version);
    }

    private static boolean isWideLandscape(String version) {
        return WIDE_LANDSCAPE_LAYOUT.equals(version) || isCivicLayout(version);
    }

    static boolean usesExpandedDistricts(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && ("2".equals(layout.version()) || usesGradedStreets(state));
    }

    static boolean usesGradedStreets(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && ("3".equals(layout.version()) || isLandscape(layout.version()));
    }

    private record Layout(String version, BlockPos site) {
    }

    static boolean isTileStart(ChunkPos center, ChunkPos source) {
        return isTileStart(center, source, 4);
    }

    private static boolean isTileStart(ChunkPos center, ChunkPos source, int tiles) {
        return isTileAxis(source.x() - center.x(), tiles) && isTileAxis(source.z() - center.z(), tiles);
    }

    private static boolean isTileAxis(int offset, int tiles) {
        return Math.abs(offset) <= tiles * TILE_CHUNKS && offset % TILE_CHUNKS == 0;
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
