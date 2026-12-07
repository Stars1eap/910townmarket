package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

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
        int[] values,
        int[] ground,
        int extent,
        Harbor harbor,
        boolean farmApproaches,
        boolean gradedStreets,
        boolean finishedRoads,
        boolean connectedFrontages,
        boolean furnishedFrontages,
        boolean civicLayout,
        boolean townHallLayout,
        boolean repairLayout
) {
    static final int STEP = 8;
    static final int EXTENT = 192;
    static final int DISTRICT_EXTENT = 248;
    static final int LEGACY_EXTENT = 272;
    static final int OLD_LANDSCAPE_EXTENT = 328;
    static final int LANDSCAPE_EXTENT = 504;

    record Harbor(int x, int z, int waterY, Direction seaward, int waterGate) {
        Harbor(int x, int z, int waterY, Direction seaward) {
            this(x, z, waterY, seaward, 0);
        }

        boolean innerBay() { return waterGate > 0; }

        boolean inGateLane(int localX, int localZ) {
            int dx = localX - x, dz = localZ - z;
            var across = seaward.getClockWise();
            int length = dx * seaward.getStepX() + dz * seaward.getStepZ();
            int width = dx * across.getStepX() + dz * across.getStepZ();
            return innerBay() && length >= waterGate - 13 && length <= waterGate + 14 && Math.abs(width) <= 5;
        }
    }

    boolean expanded() {
        return extent == DISTRICT_EXTENT || landscaped();
    }

    boolean landscaped() {
        return extent == OLD_LANDSCAPE_EXTENT || wide();
    }

    boolean wide() {
        return extent == LANDSCAPE_EXTENT;
    }

    int surfaceY(int worldX, int worldZ) {
        return interpolate(worldX, worldZ, values);
    }

    int waterDepth(int worldX, int worldZ) {
        return ground.length == values.length ? surfaceY(worldX, worldZ) - interpolate(worldX, worldZ, ground) : 0;
    }

    private int interpolate(int worldX, int worldZ, int[] samples) {
        if (step <= 0 || grid <= 1 || (long) grid * grid > samples.length) {
            return origin.getY();
        }
        double localX = (worldX - (origin.getX() - extent)) / (double) step;
        double localZ = (worldZ - (origin.getZ() - extent)) / (double) step;
        int x0 = Math.max(0, Math.min(grid - 1, (int) Math.floor(localX)));
        int z0 = Math.max(0, Math.min(grid - 1, (int) Math.floor(localZ)));
        int x1 = Math.min(grid - 1, x0 + 1);
        int z1 = Math.min(grid - 1, z0 + 1);
        double tx = Math.max(0.0, Math.min(1.0, localX - x0));
        double tz = Math.max(0.0, Math.min(1.0, localZ - z0));
        double north = samples[z0 * grid + x0] * (1.0 - tx)
                + samples[z0 * grid + x1] * tx;
        double south = samples[z1 * grid + x0] * (1.0 - tx)
                + samples[z1 * grid + x1] * tx;
        return (int) Math.round(north * (1.0 - tz) + south * tz);
    }
}
