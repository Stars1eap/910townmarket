package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

public final class MarketOutpostPiece extends StructurePiece {
    MarketOutpostPiece(BlockPos origin) {
        super(
                ModStructures.MARKET_TOWN_PIECE.get(),
                0,
                new BoundingBox(
                        origin.getX() - 92,
                        origin.getY() - 20,
                        origin.getZ() - 92,
                        origin.getX() + 92,
                        origin.getY() + 38,
                        origin.getZ() + 92
                )
        );
        // The depth/bounds constructor leaves transform fields null. In 26.3,
        // StructurePiece#placeBlock mirrors every block through that field.
        setOrientation(Direction.NORTH);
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
                boundingBox.minX() + 92,
                boundingBox.minY() + 20,
                boundingBox.minZ() + 92
        );
        RandomSource townRandom = RandomSource.create(
                origin.asLong() ^ (long) boundingBox.getXSpan() << 32
                        ^ boundingBox.getZSpan()
        );
        TownMarketTownBuilder.build(
                origin,
                townRandom,
                (pos, state) -> {
                    if (chunkBounds.isInside(pos)) {
                        // Builder coordinates are absolute world positions, while
                        // placeBlock expects coordinates local to this piece.
                        int localX = pos.getX() - boundingBox.minX();
                        int localY = pos.getY() - boundingBox.minY();
                        int localZ = boundingBox.maxZ() - pos.getZ();
                        placeBlock(
                                world,
                                state,
                                localX,
                                localY,
                                localZ,
                                chunkBounds
                        );
                    }
                },
                chunkBounds,
                (x, z) -> world.getHeight(
                        Heightmap.Types.WORLD_SURFACE_WG,
                        x,
                        z
                ) - 1,
                TownMarketTownBuilder.templatePlacer(world)
        );
        MarketOutpostDecorations.enqueue(world.getLevel(), origin);
    }
}
