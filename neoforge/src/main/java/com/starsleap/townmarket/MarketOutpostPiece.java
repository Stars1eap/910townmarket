package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

public final class MarketOutpostPiece extends StructurePiece {
    MarketOutpostPiece(BlockPos origin) {
        super(
                ModStructures.MARKET_TOWN_PIECE.get(),
                0,
                new BoundingBox(
                        origin.getX() - 60,
                        origin.getY() - 17,
                        origin.getZ() - 60,
                        origin.getX() + 60,
                        origin.getY() + 16,
                        origin.getZ() + 60
                )
        );
    }

    MarketOutpostPiece(CompoundTag tag) {
        super(ModStructures.MARKET_TOWN_PIECE.get(), tag);
    }

    @Override
    protected void addAdditionalSaveData(
            StructurePieceSerializationContext context,
            CompoundTag tag
    ) {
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
        BlockPos origin = new BlockPos(
                boundingBox.minX() + 60,
                boundingBox.minY() + 17,
                boundingBox.minZ() + 60
        );
        MarketOutpostBuilder.build(
                origin,
                random,
                (pos, state) -> {
                    if (chunkBounds.isInside(pos)) {
                        placeBlock(
                                world,
                                state,
                                pos.getX(),
                                pos.getY(),
                                pos.getZ(),
                                chunkBounds
                        );
                    }
                }
        );
        MarketOutpostDecorations.enqueue(world.getLevel(), origin);
    }
}
