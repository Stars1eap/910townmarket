package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** A reversible edit of exposed town soil, not a chunk reset or a natural-world reconstruction. */
final class CivicSurfacePatch {
    private static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState();
    private static final BlockState DIRT = Blocks.DIRT.defaultBlockState();
    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    record Edit(BlockPos pos, BlockState before, BlockState after) {}

    private CivicSurfacePatch() {}

    static List<Edit> plan(TownGenerationPlan.CivicColumn c, Function<BlockPos, BlockState> state) {
        int low = Math.min(c.legacy(), c.target());
        int high = Math.max(c.legacy(), c.target());
        if (high <= low || high - low > 8 || c.target() <= c.natural() && c.target() < c.legacy()) return List.of();
        return planColumn(c, state, low, high);
    }

    private static List<Edit> planColumn(TownGenerationPlan.CivicColumn c, Function<BlockPos, BlockState> state, int low, int high) {
        var support = state.apply(new BlockPos(c.x(), low - 1, c.z()));
        if (support != DIRT && support != STONE) return List.of();
        // Do not bury decorations, trees, flowing water or modded blocks above the legacy turf.
        for (int y = c.legacy() + 1; y <= high + 2; y++) {
            if (!state.apply(new BlockPos(c.x(), y, c.z())).isAir()) return List.of();
        }
        var edits = new ArrayList<Edit>();
        for (int y = low; y <= high; y++) {
            var pos = new BlockPos(c.x(), y, c.z());
            BlockState before = state.apply(pos);
            if (y == c.legacy() && before != GRASS) return List.of();
            if (y < c.legacy() && before != (y <= c.legacy() - 4 ? STONE : DIRT)) return List.of();
            BlockState after = y == c.target() ? GRASS : y < c.target() ? DIRT : AIR;
            if (before != after) edits.add(new Edit(pos, before, after));
        }
        return List.copyOf(edits);
    }

    static void applyGenerated(WorldGenLevel world, BoundingBox bounds, TownGenerationPlan.CivicColumn c) {
        int low = Math.min(c.legacy(), c.target());
        int high = Math.max(c.legacy(), c.target());
        if (!bounds.isInside(new BlockPos(c.x(), low, c.z()))
                || high + 2 > bounds.maxY() || high <= low || high - low > 8) return;
        for (var edit : planColumn(c, world::getBlockState, low, high)) {
            world.setBlock(edit.pos(), edit.after(), Block.UPDATE_CLIENTS);
        }
    }
}
