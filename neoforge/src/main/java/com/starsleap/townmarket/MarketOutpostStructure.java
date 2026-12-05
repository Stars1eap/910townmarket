package com.starsleap.townmarket;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

public final class MarketOutpostStructure extends Structure {
    public static final MapCodec<MarketOutpostStructure> CODEC =
            simpleCodec(MarketOutpostStructure::new);

    public MarketOutpostStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMinBlockX() + 8;
        int z = context.chunkPos().getMinBlockZ() + 8;
        Integer y = findDryFlatHeight(context, x, z);
        if (y == null) {
            return Optional.empty();
        }
        BlockPos origin = new BlockPos(x, y, z);
        return Optional.of(new GenerationStub(
                origin,
                builder -> builder.addPiece(new MarketOutpostPiece(origin))
        ));
    }

    private static Integer findDryFlatHeight(
            GenerationContext context,
            int centerX,
            int centerZ
    ) {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        int validSamples = 0;
        int rejectedSamples = 0;
        for (int dx = -80; dx <= 80; dx += 20) {
            for (int dz = -80; dz <= 80; dz += 20) {
                int x = centerX + dx;
                int z = centerZ + dz;
                int height = context.chunkGenerator().getFirstOccupiedHeight(
                        x,
                        z,
                        Heightmap.Types.WORLD_SURFACE_WG,
                        context.heightAccessor(),
                        context.randomState()
                );
                NoiseColumn column = context.chunkGenerator().getBaseColumn(
                        x,
                        z,
                        context.heightAccessor(),
                        context.randomState()
                );
                BlockState surface = column.getBlock(height - 1);
                BlockState above = column.getBlock(height);
                if (height <= context.heightAccessor().getMinY() + 4
                        || surface.isAir()
                        || !surface.getFluidState().isEmpty()
                        || !above.getFluidState().isEmpty()) {
                    rejectedSamples++;
                    continue;
                }
                validSamples++;
                min = Math.min(min, height);
                max = Math.max(max, height);
            }
        }
        // The old check rejected almost every village as soon as the town grew
        // past 100 blocks. Keep a dry, buildable sample majority and allow the
        // foundation/terrain adaptation to handle ordinary hills.
        if (validSamples < 72 || rejectedSamples > 9 || max - min > 5) {
            return null;
        }
        return (min + max) / 2;
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.MARKET_TOWN_TYPE.get();
    }
}
