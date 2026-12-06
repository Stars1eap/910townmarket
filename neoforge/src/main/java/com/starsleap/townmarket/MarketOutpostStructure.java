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
    private static final int[][] LOCAL_SITE_OFFSETS = {
            {8, 8}, {8, 4}, {4, 8}, {12, 8},
            {8, 12}, {4, 4}, {12, 4}, {4, 12}, {12, 12}
    };
    public static final MapCodec<MarketOutpostStructure> CODEC =
            simpleCodec(MarketOutpostStructure::new);

    public MarketOutpostStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        StarterSite site = findLocalSite(context);
        if (site == null) {
            return Optional.empty();
        }
        MarketTownHeightGrid heights = sampleHeightGrid(context, site.origin());
        return Optional.of(new GenerationStub(
                site.origin(),
                builder -> builder.addPiece(new MarketOutpostPiece(
                        site.origin(),
                        site.origin(),
                        heights
                ))
        ));
    }

    private static MarketTownHeightGrid sampleHeightGrid(
            GenerationContext context,
            BlockPos origin
    ) {
        int span = MarketTownHeightGrid.EXTENT * 2;
        int step = MarketTownHeightGrid.STEP;
        int grid = span / step + 1;
        int[] values = new int[grid * grid];
        int minX = origin.getX() - MarketTownHeightGrid.EXTENT;
        int minZ = origin.getZ() - MarketTownHeightGrid.EXTENT;
        for (int z = 0; z < grid; z++) {
            for (int x = 0; x < grid; x++) {
                values[z * grid + x] = context.chunkGenerator()
                        .getFirstOccupiedHeight(
                                minX + x * step,
                                minZ + z * step,
                                Heightmap.Types.WORLD_SURFACE_WG,
                                context.heightAccessor(),
                                context.randomState()
                        );
            }
        }
        return new MarketTownHeightGrid(origin, step, grid, values);
    }

    private static StarterSite findLocalSite(GenerationContext context) {
        int baseX = context.chunkPos().getMinBlockX();
        int baseZ = context.chunkPos().getMinBlockZ();
        StarterSite fallback = null;
        for (int[] offset : LOCAL_SITE_OFFSETS) {
            int x = baseX + offset[0];
            int z = baseZ + offset[1];
            int height = context.chunkGenerator().getFirstOccupiedHeight(
                    x,
                    z,
                    Heightmap.Types.WORLD_SURFACE_WG,
                    context.heightAccessor(),
                    context.randomState()
            );
            if (height <= context.heightAccessor().getMinY() + 4) {
                continue;
            }
            StarterSite candidate = new StarterSite(new BlockPos(x, height, z));
            if (fallback == null) {
                fallback = candidate;
            }
            NoiseColumn column = context.chunkGenerator().getBaseColumn(
                    x,
                    z,
                    context.heightAccessor(),
                    context.randomState()
            );
            BlockState surface = column.getBlock(height - 1);
            BlockState above = column.getBlock(height);
            if (!surface.isAir()
                    && surface.getFluidState().isEmpty()
                    && above.getFluidState().isEmpty()) {
                return candidate;
            }
        }
        return fallback;
    }

    private record StarterSite(BlockPos origin) {
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.MARKET_TOWN_TYPE.get();
    }
}
