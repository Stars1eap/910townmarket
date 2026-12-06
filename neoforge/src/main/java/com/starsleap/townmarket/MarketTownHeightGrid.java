package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;

/**
 * A compact terrain sample captured by the structure generator. Keeping the
 * surface heights in the structure piece prevents chunk generation from
 * reading its neighbours and keeps the generated roads and building pads
 * aligned with the same deterministic site.
 */
record MarketTownHeightGrid(
        BlockPos origin,
        int step,
        int grid,
        int[] values
) {
    static final int STEP = 8;
    static final int EXTENT = 272;

    int surfaceY(int worldX, int worldZ) {
        if (step <= 0 || grid <= 1 || values.length < grid * grid) {
            return origin.getY();
        }
        double localX = (worldX - (origin.getX() - EXTENT)) / (double) step;
        double localZ = (worldZ - (origin.getZ() - EXTENT)) / (double) step;
        int x0 = Math.max(0, Math.min(grid - 1, (int) Math.floor(localX)));
        int z0 = Math.max(0, Math.min(grid - 1, (int) Math.floor(localZ)));
        int x1 = Math.min(grid - 1, x0 + 1);
        int z1 = Math.min(grid - 1, z0 + 1);
        double tx = Math.max(0.0, Math.min(1.0, localX - x0));
        double tz = Math.max(0.0, Math.min(1.0, localZ - z0));
        double north = values[z0 * grid + x0] * (1.0 - tx)
                + values[z0 * grid + x1] * tx;
        double south = values[z1 * grid + x0] * (1.0 - tx)
                + values[z1 * grid + x1] * tx;
        return (int) Math.round(north * (1.0 - tz) + south * tz);
    }
}
