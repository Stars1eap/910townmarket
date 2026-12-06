package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

public final class MarketOutpostPiece extends StructurePiece {
    private static final String TOWN_ORIGIN_KEY = "TownOrigin";
    private final BlockPos townOrigin;

    MarketOutpostPiece(BlockPos anchor, BlockPos townOrigin) {
        super(
                ModStructures.MARKET_TOWN_PIECE.get(),
                0,
                new BoundingBox(
                        anchor.getX() - 96,
                        anchor.getY() - 24,
                        anchor.getZ() - 96,
                        anchor.getX() + 96,
                        anchor.getY() + 44,
                        anchor.getZ() + 96
                )
        );
        this.townOrigin = townOrigin.immutable();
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
    }

    @Override
    public void postProcess(
            WorldGenLevel world,
            StructureManager structureManager,
            ChunkGenerator generator,
            net.minecraft.util.RandomSource random,
            BoundingBox chunkBounds,
            ChunkPos chunkPos,
            BlockPos pivot
    ) {
        // Vanilla world generation only permits writes inside the current chunk
        // and limits neighbouring reads to a one-chunk radius. The full town is
        // therefore materialized after its complete chunk footprint is loaded.
        MarketOutpostDecorations.enqueueGeneration(
                world.getLevel(),
                townOrigin
        );
    }
}
