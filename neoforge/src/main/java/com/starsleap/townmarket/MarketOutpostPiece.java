package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.util.RandomSource;

public final class MarketOutpostPiece extends StructurePiece {
    private static final String TOWN_ORIGIN_KEY = "TownOrigin";
    private static final String HEIGHT_STEP_KEY = "HeightStep";
    private static final String HEIGHT_GRID_KEY = "HeightGrid";
    private static final String HEIGHT_VALUES_KEY = "HeightValues";
    private static final String GROUND_VALUES_KEY = "GroundValues";
    private static final String TILED_KEY = "Tiled";
    private static final String EXTENT_KEY = "TownExtent";
    private static final String FARM_APPROACHES_KEY = "FarmApproaches";
    private static final String GRADED_STREETS_KEY = "GradedStreets";
    private static final String FINISHED_ROADS_KEY = "FinishedRoads";
    private static final String CONNECTED_FRONTAGES_KEY = "ConnectedFrontages";
    private static final String FURNISHED_FRONTAGES_KEY = "FurnishedFrontages";
    private static final String CIVIC_LAYOUT_KEY = "CivicLayout";
    private static final String TOWN_HALL_LAYOUT_KEY = "TownHallLayout";
    private static final String SIX_RINGS_KEY = "SixRings";
    private static final String LIVED_IN_TOWN_KEY = "LivedInTown";
    private static final String LARGE_CITY_KEY = "LargeCity";
    private static final String RURAL_SETTLEMENTS_KEY = "RuralSettlements";
    private static final String TERRACE_STREETS_KEY = "TerraceStreets";
    private static final String CIVIC_CROSSROADS_KEY = "CivicCrossroads";
    private static final String GATE_TOWN_KEY = "GateTown";
    private static final String CIVIC_TERRAIN_KEY = "CivicTerrain";
    private static final String CONTOUR_STREETS_KEY = "ContourStreets";
    private static final String CONTOURED_LAYOUT_KEY = "ContouredLayout";
    private static final String ADAPTIVE_LAYOUT_KEY = "AdaptiveLayout";
    private static final String REPAIR_LAYOUT_KEY = "RepairLayout";
    private static final String CHAPTER_TWO_KEY = "ChapterTwoLayout";
    private static final String HARBOR_KEY = "Harbor";
    private final BlockPos townOrigin;
    private final MarketTownHeightGrid heights;
    private final boolean tiled;
    private final boolean protectStructures;

    MarketOutpostPiece(
            BlockPos townOrigin,
            MarketTownHeightGrid heights,
            BoundingBox bounds
    ) {
        super(ModStructures.MARKET_TOWN_PIECE.get(), 0, bounds);
        this.townOrigin = townOrigin.immutable();
        this.heights = heights;
        this.tiled = true;
        this.protectStructures = false;
        setOrientation(Direction.NORTH);
    }

    MarketOutpostPiece(CompoundTag tag) {
        super(ModStructures.MARKET_TOWN_PIECE.get(), tag);
        this.townOrigin = tag.getIntArray(TOWN_ORIGIN_KEY)
                .filter(values -> values.length == 3)
                .map(values -> new BlockPos(values[0], values[1], values[2]))
                .orElseGet(() -> new BlockPos(
                        boundingBox.minX() + 8,
                        boundingBox.minY() + 20,
                        boundingBox.minZ() + 8
                ));
        int step = tag.getIntOr(HEIGHT_STEP_KEY, 0);
        int grid = tag.getIntOr(HEIGHT_GRID_KEY, 0);
        int[] values = tag.getIntArray(HEIGHT_VALUES_KEY)
                .orElseGet(() -> new int[0]);
        this.tiled = tag.getBooleanOr(TILED_KEY, false);
        this.protectStructures = tag.getBooleanOr("ProtectOtherStructures", false);
        this.heights = new MarketTownHeightGrid(
                townOrigin,
                step,
                grid,
                values,
                tag.getIntArray(GROUND_VALUES_KEY).orElseGet(() -> new int[0]),
                readExtent(tag, tiled),
                tag.getIntArray(HARBOR_KEY).filter(data -> data.length == 4 || data.length == 5)
                        .map(data -> new MarketTownHeightGrid.Harbor(data[0], data[1], data[2],
                                Direction.from3DDataValue(data[3]), data.length == 5 ? data[4] : 0))
                        .filter(harbor -> harbor.seaward().getAxis().isHorizontal()).orElse(null),
                tag.getBooleanOr(FARM_APPROACHES_KEY, false),
                tag.getBooleanOr(GRADED_STREETS_KEY, false),
                tag.getBooleanOr(FINISHED_ROADS_KEY, false),
                tag.getBooleanOr(CONNECTED_FRONTAGES_KEY, false),
                tag.getBooleanOr(FURNISHED_FRONTAGES_KEY, false),
                tag.getBooleanOr(CIVIC_LAYOUT_KEY, false),
                tag.getBooleanOr(TOWN_HALL_LAYOUT_KEY, false),
                tag.getBooleanOr(REPAIR_LAYOUT_KEY, false),
                tag.getBooleanOr(ADAPTIVE_LAYOUT_KEY, false),
                tag.getBooleanOr(CONTOURED_LAYOUT_KEY, false),
                tag.getBooleanOr(CHAPTER_TWO_KEY, false),
                tag.getBooleanOr(CONTOUR_STREETS_KEY, false),
                tag.getBooleanOr(CIVIC_TERRAIN_KEY, false),
                tag.getBooleanOr(SIX_RINGS_KEY, false),
                tag.getBooleanOr(GATE_TOWN_KEY, false),
                tag.getBooleanOr(CIVIC_CROSSROADS_KEY, false),
                tag.getBooleanOr(LIVED_IN_TOWN_KEY, false),
                tag.getBooleanOr(TERRACE_STREETS_KEY, false),
                tag.getBooleanOr(RURAL_SETTLEMENTS_KEY, false),
                tag.getBooleanOr(LARGE_CITY_KEY, false),
                tag.getBooleanOr("OpenCity", false),
                tag.getBooleanOr("StreetNetwork", false),
                tag.getBooleanOr("SettledCity", false),
                tag.getBooleanOr("NeighborhoodInfill", false),
                tag.getBooleanOr("FinishedEarthworks", false),
                tag.getBooleanOr("WorkingNeighborhoods", false)
        );
    }

    private static int readExtent(CompoundTag tag, boolean tiled) {
        if (!tiled) return MarketTownHeightGrid.LEGACY_EXTENT;
        int extent = tag.getIntOr(EXTENT_KEY, 0);
        if (tag.getBooleanOr(ADAPTIVE_LAYOUT_KEY, false) && MarketTownHeightGrid.validAdaptiveExtent(extent)) return extent;
        return switch (extent) {
            case MarketTownHeightGrid.DISTRICT_EXTENT, MarketTownHeightGrid.OLD_LANDSCAPE_EXTENT,
                 MarketTownHeightGrid.LANDSCAPE_EXTENT -> extent;
            default -> MarketTownHeightGrid.EXTENT;
        };
    }

    BlockPos townOrigin() {
        return townOrigin;
    }

    boolean isCompact() {
        return tiled;
    }

    MarketTownHeightGrid heights() {
        return heights;
    }

    @Override
    protected void addAdditionalSaveData(
            StructurePieceSerializationContext context,
            CompoundTag tag
    ) {
        if (protectStructures) tag.putBoolean("ProtectOtherStructures", true);
        tag.putIntArray(
                TOWN_ORIGIN_KEY,
                new int[]{
                        townOrigin.getX(),
                        townOrigin.getY(),
                        townOrigin.getZ()
                }
        );
        tag.putInt(HEIGHT_STEP_KEY, heights.step());
        tag.putInt(HEIGHT_GRID_KEY, heights.grid());
        tag.putIntArray(HEIGHT_VALUES_KEY, heights.values());
        if (tiled) {
            tag.putIntArray(GROUND_VALUES_KEY, heights.ground());
            tag.putInt(EXTENT_KEY, heights.extent());
            if (heights.farmApproaches()) {
                tag.putBoolean(FARM_APPROACHES_KEY, true);
            }
            if (heights.gradedStreets()) {
                tag.putBoolean(GRADED_STREETS_KEY, true);
            }
            if (heights.finishedRoads()) {
                tag.putBoolean(FINISHED_ROADS_KEY, true);
            }
            if (heights.connectedFrontages()) tag.putBoolean(CONNECTED_FRONTAGES_KEY, true);
            if (heights.furnishedFrontages()) tag.putBoolean(FURNISHED_FRONTAGES_KEY, true);
            if (heights.civicLayout()) tag.putBoolean(CIVIC_LAYOUT_KEY, true);
            if (heights.townHallLayout()) tag.putBoolean(TOWN_HALL_LAYOUT_KEY, true);
            if (heights.adaptiveLayout()) tag.putBoolean(ADAPTIVE_LAYOUT_KEY, true);
            if (heights.chapterTwoLayout()) tag.putBoolean(CHAPTER_TWO_KEY, true);
            if (heights.sixRings()) tag.putBoolean(SIX_RINGS_KEY, true);
            if (heights.livedInTown()) tag.putBoolean(LIVED_IN_TOWN_KEY, true);
            if (heights.largeCity()) tag.putBoolean(LARGE_CITY_KEY, true);
            if (heights.openCity()) tag.putBoolean("OpenCity", true);
            if (heights.streetNetwork()) tag.putBoolean("StreetNetwork", true);
            if (heights.settledCity()) tag.putBoolean("SettledCity", true);
            if (heights.neighborhoodInfill()) tag.putBoolean("NeighborhoodInfill", true);
            if (heights.finishedEarthworks()) tag.putBoolean("FinishedEarthworks", true);
            if (heights.workingNeighborhoods()) tag.putBoolean("WorkingNeighborhoods", true);
            if (heights.ruralSettlements()) tag.putBoolean(RURAL_SETTLEMENTS_KEY, true);
            if (heights.terraceStreets()) tag.putBoolean(TERRACE_STREETS_KEY, true);
            if (heights.civicCrossroads()) tag.putBoolean(CIVIC_CROSSROADS_KEY, true);
            if (heights.gateTown()) tag.putBoolean(GATE_TOWN_KEY, true);
            if (heights.civicTerrain()) tag.putBoolean(CIVIC_TERRAIN_KEY, true);
            if (heights.contourStreets()) tag.putBoolean(CONTOUR_STREETS_KEY, true);
            if (heights.contouredLayout()) tag.putBoolean(CONTOURED_LAYOUT_KEY, true);
            if (heights.repairLayout()) tag.putBoolean(REPAIR_LAYOUT_KEY, true);
            if (heights.harbor() != null) {
                var harbor = heights.harbor();
                tag.putIntArray(HARBOR_KEY, new int[]{harbor.x(), harbor.z(), harbor.waterY(),
                        harbor.seaward().get3DDataValue(), harbor.waterGate()});
            }
        }
        tag.putBoolean(TILED_KEY, tiled);
    }

    @Override
    public void postProcess(
            WorldGenLevel world,
            StructureManager structureManager,
            ChunkGenerator generator,
            RandomSource random,
            BoundingBox chunkBounds,
            ChunkPos chunkPos,
            BlockPos pivot
    ) {
        if (tiled) {
            if (MarketOutpostWorldgen.hasLegacyTown(world.getLevel()) || structureManager
                    .startsForStructure(chunkPos.x(), chunkPos.z(), structure -> structure instanceof MarketOutpostStructure)
                    .stream().flatMap(start -> start.getPieces().stream())
                    .anyMatch(piece -> piece instanceof MarketOutpostPiece legacy && !legacy.tiled)) {
                return;
            }
            var plan = TownGenerationPlan.get(world, heights);
            if (protectStructures && !TownStructureCompatibility.clear(structureManager, chunkPos, chunkBounds,
                    plan.affectedFloor(chunkPos), MarketOutpostDecorations.completionMarker(townOrigin, world.getMinY()))) {
                return;
            }
            var placedLogs = plan.placeChunk(world, chunkPos, chunkBounds);
            MarketOutpostDecorations.queueMarketCanopyCleanup(world.getLevel(), chunkPos, heights, placedLogs);
        } else {
            TownMarketTownBuilder.build(
                    townOrigin,
                    RandomSource.create(world.getSeed() ^ townOrigin.asLong()),
                    (position, state) -> world.setBlock(position, state, 2),
                    chunkBounds,
                    heights::surfaceY,
                    TownMarketTownBuilder.templatePlacer(world)
            );
        }
        BlockPos marker = MarketOutpostDecorations.completionMarker(townOrigin, world.getMinY());
        if (chunkBounds.isInside(marker)) {
            world.setBlock(marker, Blocks.BEDROCK.defaultBlockState(), 2);
        }
    }
}
