package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.function.BiConsumer;
import java.util.function.Function;

/** A bounded pre-placement pass, not a world-wide liquid or cave remover. */
final class TownConstructionFluids {
    static final int BED_DEPTH = 12;
    private static final int HEADROOM = 4;

    private TownConstructionFluids() {}

    static void prepare(BoundingBox bounds, int x, int z, int grade, boolean dry,
                        Function<BlockPos, BlockState> read, BiConsumer<BlockPos, BlockState> write) {
        if (x < bounds.minX() || x > bounds.maxX() || z < bounds.minZ() || z > bounds.maxZ()) return;
        var pos = new BlockPos.MutableBlockPos();
        for (int y = Math.max(bounds.minY(), grade - BED_DEPTH); y <= Math.min(bounds.maxY(), grade + HEADROOM); y++) {
            var state = read.apply(pos.set(x, y, z));
            if (state.hasBlockEntity()) continue;
            var fluid = state.getFluidState().getType();
            boolean lava = fluid == Fluids.LAVA || fluid == Fluids.FLOWING_LAVA;
            boolean water = fluid == Fluids.WATER || fluid == Fluids.FLOWING_WATER;
            if (!lava && !(dry && water)) continue;
            write.accept(pos, y <= grade ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
    }
}
