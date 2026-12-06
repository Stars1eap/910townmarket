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
    private static final int COMPLETION_MARKER_Y = -56;
    private final BlockPos townOrigin;
    private final MarketTownHeightGrid heights;

    MarketOutpostPiece(
            BlockPos anchor,
            BlockPos townOrigin,
            MarketTownHeightGrid heights
    ) {
        super(
                ModStructures.MARKET_TOWN_PIECE.get(),
                0,
                new BoundingBox(
                        anchor.getX() - 272,
                        anchor.getY() - 64,
                        anchor.getZ() - 272,
                        anchor.getX() + 272,
                        anchor.getY() + 128,
                        anchor.getZ() + 272
                )
        );
        this.townOrigin = townOrigin.immutable();
        this.heights = heights;
        // The depth/bounds constructor leaves transform fields null. In 26.3,
        // StructurePiece#placeBlock mirrors every block through that field.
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
        this.heights = new MarketTownHeightGrid(
                townOrigin,
                step,
                grid,
                values
        );
    }

    BlockPos townOrigin() {
        return townOrigin;
    }

    @Override
    protected void addAdditionalSaveData(
            StructurePieceSerializationContext context,
            CompoundTag tag
    ) {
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
        TownMarketTownBuilder.build(
                townOrigin,
                RandomSource.create(world.getSeed() ^ townOrigin.asLong()),
                (position, state) -> {
                    if (chunkBounds.isInside(position)) {
                        world.setBlock(position, state, 2);
                    }
                },
                chunkBounds,
                heights::surfaceY,
                TownMarketTownBuilder.templatePlacer(world)
        );
        BlockPos marker = townOrigin.offset(0, COMPLETION_MARKER_Y, 0);
        if (chunkBounds.isInside(marker)) {
            world.setBlock(marker, Blocks.BEDROCK.defaultBlockState(), 2);
        }
    }
}
