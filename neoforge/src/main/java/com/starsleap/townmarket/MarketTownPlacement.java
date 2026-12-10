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
import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

final class MarketTownPlacement implements StructurePlacement {
    static final MapCodec<MarketTownPlacement> CODEC = MapCodec.unit(MarketTownPlacement::new);
    private static final int TILE_CHUNKS = 8;
    private static final String ADAPTIVE_LAYOUT = "9";
    private static final String CONTOURED_LAYOUT = "10";
    private static final String CHAPTER_TWO_LAYOUT = "11";
    private static final String CONTOUR_STREETS_LAYOUT = "12";
    private static final String CIVIC_TERRAIN_LAYOUT = "13";
    private static final String SIX_RINGS_LAYOUT = "14";
    private static final String LEGACY_GATE_TOWN_LAYOUT = "15";
    private static final String GATE_TOWN_LAYOUT = "16";
    private static final String LIVED_IN_TOWN_LAYOUT = "17";
    private static final String RURAL_SETTLEMENTS_LAYOUT = "19";
    private static final String LARGE_CITY_LAYOUT = "20";
    private static final String OPEN_CITY_LAYOUT = "21";
    private static final String STREET_NETWORK_LAYOUT = "22";
    private static final String SETTLED_CITY_LAYOUT = "23";
    private static final String NEIGHBORHOOD_INFILL_LAYOUT = "24";
    static final String FINISHED_EARTHWORKS_LAYOUT = "25";
    static final String WORKING_NEIGHBORHOODS_LAYOUT = "26";
    private static final String TERRACE_STREETS_LAYOUT = "18";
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
        Path world = level.getServer().getWorldPath(LevelResource.ROOT);
        RandomState state = level.getChunkSource().randomState();
        try {
            if (shouldSurvey(Files.isRegularFile(layoutMarker(world)), level.getServer().getWorldData().overworldData().isInitialized(),
                    level.getServer().getWorldGenSettings().options().generateStructures())) {
                var survey = MarketOutpostStructure.selectLandscapeSite(level);
                writeAdaptiveLayout(world, survey);
                if (survey != null) {
                    TownMarketMod.LOGGER.info("Selected the 910 landscape town site at {} ({} blocks per side)",
                            survey.origin(), 2 * survey.extent() + 1);
                } else {
                    TownMarketMod.LOGGER.info("No suitable dry land was found for a 910 town within the bounded survey");
                }
            }
            Layout layout = readLayout(world);
            if (layout != null) TILED_WORLDS.put(state, layout);
        } catch (IOException | NumberFormatException error) {
            throw new IllegalStateException("Could not load the 910 town layout for this world", error);
        }
    }

    static boolean shouldSurvey(boolean hasLayout, boolean initialized, boolean structuresEnabled) {
        return structuresEnabled && !hasLayout && !initialized;
    }

    private static Path layoutMarker(Path world) {
        return world.resolve("data").resolve("townmarket910").resolve("compact-town-layout");
    }

    static void writeAdaptiveLayout(Path world, MarketOutpostStructure.LandscapeSite survey) throws IOException {
        String contents = WORKING_NEIGHBORHOODS_LAYOUT + "\n";
        if (survey != null) {
            BlockPos pos = survey.origin();
            contents += pos.getX() + " " + pos.getY() + " " + pos.getZ() + "\n" + survey.extent() + "\n";
        }
        AtomicFiles.writeString(layoutMarker(world), contents, false);
    }

    static Layout readLayout(Path world) throws IOException {
        Path marker = layoutMarker(world);
        if (!Files.isRegularFile(marker)) return null;
        var lines = Files.readAllLines(marker);
        if (lines.isEmpty()) return null;
        String version = lines.getFirst().strip();
        BlockPos site = null;
        if (isLandscape(version) && lines.size() > 1) {
            String[] coordinates = lines.get(1).strip().split(" +");
            if (coordinates.length != 3) throw new IOException("Invalid town coordinates");
            site = new BlockPos(Integer.parseInt(coordinates[0]), Integer.parseInt(coordinates[1]), Integer.parseInt(coordinates[2]));
        }
        int extent = isWideLandscape(version) ? MarketTownHeightGrid.LANDSCAPE_EXTENT : MarketTownHeightGrid.OLD_LANDSCAPE_EXTENT;
        if (isAdaptiveLayout(version) && site != null) {
            if (lines.size() < 3) throw new IOException("Missing adaptive town extent");
            extent = Integer.parseInt(lines.get(2).strip());
            if (!MarketTownHeightGrid.validAdaptiveExtent(extent)) throw new IOException("Invalid adaptive town extent");
        }
        return new Layout(version, site, extent);
    }

    @Override
    public boolean isStructureChunk(ChunkGeneratorStructureState state, int sourceX, int sourceZ) {
        ChunkPos center = sourceChunk(state.randomState(), state.getDimensionOrigin());
        var layout = TILED_WORLDS.get(state.randomState());
        int tiles = usesAdaptiveLayout(state.randomState()) ? tileRadius(layout.extent())
                : usesWideLandscape(state.randomState()) ? 4 : 3;
        return layout != null && center != null && isTileStart(center, new ChunkPos(sourceX, sourceZ), tiles);
    }

    static ChunkPos sourceChunk(RandomState state, ChunkPos vanillaOrigin) {
        if (!usesLandscape(state)) return vanillaOrigin;
        BlockPos site = landscapeSite(state);
        return site == null ? null : ChunkPos.containing(site);
    }

    static Layout activeLayout(ServerLevel level) {
        return TILED_WORLDS.get(level.getChunkSource().randomState());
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
        return layout != null && (TOWN_HALL_LAYOUT.equals(layout.version()) || (REPAIR_LAYOUT.equals(layout.version()) || isAdaptiveLayout(layout.version())));
    }

    static boolean usesRepairLayout(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && (REPAIR_LAYOUT.equals(layout.version()) || isAdaptiveLayout(layout.version()));
    }

    private static boolean isCivicLayout(String version) {
        return CIVIC_LAYOUT.equals(version) || TOWN_HALL_LAYOUT.equals(version) || REPAIR_LAYOUT.equals(version) || isAdaptiveLayout(version);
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

    static boolean usesAdaptiveLayout(RandomState state) {
        var layout = TILED_WORLDS.get(state);
        return layout != null && isAdaptiveLayout(layout.version());
    }

    private static boolean isAdaptiveLayout(String version) {
        return ADAPTIVE_LAYOUT.equals(version) || CONTOURED_LAYOUT.equals(version) || hasChapterTwo(version);
    }

    static boolean usesContouredLayout(RandomState state) {
        var layout = TILED_WORLDS.get(state);
        return layout != null && (CONTOURED_LAYOUT.equals(layout.version()) || hasChapterTwo(layout.version()));
    }

    static boolean usesChapterTwoLayout(RandomState state) {
        var layout = TILED_WORLDS.get(state);
        return layout != null && hasChapterTwo(layout.version());
    }

    private static boolean hasChapterTwo(String version) {
        return CHAPTER_TWO_LAYOUT.equals(version) || hasContourStreets(version);
    }

    private static boolean hasContourStreets(String version) {
        return CONTOUR_STREETS_LAYOUT.equals(version) || CIVIC_TERRAIN_LAYOUT.equals(version) || SIX_RINGS_LAYOUT.equals(version)
                || LEGACY_GATE_TOWN_LAYOUT.equals(version) || GATE_TOWN_LAYOUT.equals(version) || LIVED_IN_TOWN_LAYOUT.equals(version)
                || hasTerraceStreets(version);
    }

    static boolean usesCivicTerrain(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && (CIVIC_TERRAIN_LAYOUT.equals(layout.version()) || SIX_RINGS_LAYOUT.equals(layout.version()));
    }

    static boolean usesGateTown(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && (LEGACY_GATE_TOWN_LAYOUT.equals(layout.version()) || GATE_TOWN_LAYOUT.equals(layout.version()) || LIVED_IN_TOWN_LAYOUT.equals(layout.version()) || hasTerraceStreets(layout.version()));
    }

    static boolean usesCivicCrossroads(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && GATE_TOWN_LAYOUT.equals(layout.version());
    }

    private static boolean hasTerraceStreets(String version) {
        return TERRACE_STREETS_LAYOUT.equals(version) || RURAL_SETTLEMENTS_LAYOUT.equals(version) || LARGE_CITY_LAYOUT.equals(version) || OPEN_CITY_LAYOUT.equals(version) || hasStreetNetwork(version);
    }

    static boolean usesOpenCity(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && (OPEN_CITY_LAYOUT.equals(layout.version()) || hasStreetNetwork(layout.version()));
    }

    static boolean usesStreetNetwork(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && hasStreetNetwork(layout.version());
    }

    private static boolean hasStreetNetwork(String version) {
        return STREET_NETWORK_LAYOUT.equals(version) || SETTLED_CITY_LAYOUT.equals(version) || NEIGHBORHOOD_INFILL_LAYOUT.equals(version) || isEarthworks(version);
    }

    static boolean usesFinishedEarthworks(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && isEarthworks(layout.version());
    }

    private static boolean isEarthworks(String version) {
        return FINISHED_EARTHWORKS_LAYOUT.equals(version) || WORKING_NEIGHBORHOODS_LAYOUT.equals(version);
    }

    static boolean usesWorkingNeighborhoods(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && WORKING_NEIGHBORHOODS_LAYOUT.equals(layout.version());
    }

    static boolean usesNeighborhoodInfill(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && NEIGHBORHOOD_INFILL_LAYOUT.equals(layout.version());
    }

    static boolean usesSettledCity(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && SETTLED_CITY_LAYOUT.equals(layout.version());
    }

    static boolean usesLargeCity(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && LARGE_CITY_LAYOUT.equals(layout.version());
    }

    static boolean usesRuralSettlements(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && RURAL_SETTLEMENTS_LAYOUT.equals(layout.version());
    }

    static boolean usesTerraceStreets(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && TERRACE_STREETS_LAYOUT.equals(layout.version());
    }

    static boolean usesLivedInTown(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && LIVED_IN_TOWN_LAYOUT.equals(layout.version());
    }

    static String registrationAdvice(ServerLevel level) {
        return usesGateTown(level.getChunkSource().randomState())
                ? "到南门或北门门口找门卫登记" : "到南门或北门外的边境站登记";
    }

    static boolean usesSixRings(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && SIX_RINGS_LAYOUT.equals(layout.version());
    }

    static boolean usesContourStreets(RandomState state) {
        Layout layout = TILED_WORLDS.get(state);
        return layout != null && hasContourStreets(layout.version());
    }

    static int landscapeExtent(RandomState state) {
        return TILED_WORLDS.get(state).extent();
    }

    static int tileRadius(int extent) {
        // Include the corner farthest from the anchor chunk's north-west point.
        return Math.floorDiv(extent + 16 + TILE_CHUNKS * 8, TILE_CHUNKS * 16);
    }

    record Layout(String version, BlockPos site, int extent) {
    }

    static boolean isTileStart(ChunkPos center, ChunkPos source) {
        return isTileStart(center, source, 4);
    }

    static boolean isTileStart(ChunkPos center, ChunkPos source, int tiles) {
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
