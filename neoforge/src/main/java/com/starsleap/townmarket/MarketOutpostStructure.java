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
    private static final int MAX_HEIGHT_DIFFERENCE = 8;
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
        HeightStats quick = sampleArea(context, centerX, centerZ, 60, 30);
        if (quick == null || quick.difference() > MAX_HEIGHT_DIFFERENCE) {
            return null;
        }
        HeightStats full = sampleArea(context, centerX, centerZ, 80, 20);
        if (full == null || full.difference() > MAX_HEIGHT_DIFFERENCE) {
            return null;
        }
        return (full.min + full.max) / 2;
    }

    private static HeightStats sampleArea(
            GenerationContext context,
            int centerX,
            int centerZ,
            int radius,
            int step
    ) {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        int validSamples = 0;
        int rejectedSamples = 0;
        for (int dx = -radius; dx <= radius; dx += step) {
            for (int dz = -radius; dz <= radius; dz += step) {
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
        int totalSamples = ((radius * 2 / step) + 1);
        totalSamples *= totalSamples;
        int validThreshold = Math.max(1, (int) Math.ceil(totalSamples * 0.88));
        int rejectedLimit = Math.max(1, totalSamples - validThreshold);
        if (validSamples < validThreshold || rejectedSamples > rejectedLimit) {
            return null;
        }
        return new HeightStats(min, max, validSamples, rejectedSamples);
    }

    private record HeightStats(int min, int max, int valid, int rejected) {
        int difference() {
            return max - min;
        }
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.MARKET_TOWN_TYPE.get();
    }
}
