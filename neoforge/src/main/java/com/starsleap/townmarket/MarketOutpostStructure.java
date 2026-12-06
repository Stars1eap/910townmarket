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
    private static final int GOOD_HEIGHT_DIFFERENCE = 8;
    public static final MapCodec<MarketOutpostStructure> CODEC =
            simpleCodec(MarketOutpostStructure::new);

    public MarketOutpostStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos anchor = new BlockPos(
                context.chunkPos().getMinBlockX() + 8,
                0,
                context.chunkPos().getMinBlockZ() + 8
        );
        StarterSite site = findStarterSite(context, anchor.getX(), anchor.getZ());
        if (site == null) {
            return Optional.empty();
        }
        BlockPos anchored = anchor.atY(site.height());
        return Optional.of(new GenerationStub(
                anchored,
                builder -> builder.addPiece(new MarketOutpostPiece(
                        anchored,
                        site.origin()
                ))
        ));
    }

    private static StarterSite findStarterSite(
            GenerationContext context,
            int originX,
            int originZ
    ) {
        StarterSite best = null;
        for (int radius = 128; radius <= 512; radius += 64) {
            for (int step = 0; step < 16; step++) {
                double angle = Math.PI * 2.0 * step / 16.0;
                int centerX = originX
                        + (int) Math.round(Math.cos(angle) * radius);
                int centerZ = originZ
                        + (int) Math.round(Math.sin(angle) * radius);
                HeightStats quick = sampleArea(context, centerX, centerZ, 60, 30);
                if (quick == null) {
                    continue;
                }
                HeightStats full = sampleArea(context, centerX, centerZ, 80, 20);
                if (full == null) {
                    continue;
                }
                int difference = full.difference();
                StarterSite candidate = new StarterSite(
                        new BlockPos(
                                centerX,
                                (full.min + full.max) / 2,
                                centerZ
                        ),
                        difference
                );
                if (difference <= GOOD_HEIGHT_DIFFERENCE) {
                    return candidate;
                }
                if (best == null || difference < best.difference()) {
                    best = candidate;
                }
            }
        }
        return best;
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
        if (rejectedSamples != 0 || validSamples != totalSamples) {
            return null;
        }
        return new HeightStats(min, max, validSamples, rejectedSamples);
    }

    private record StarterSite(BlockPos origin, int difference) {
        int height() {
            return origin.getY();
        }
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
