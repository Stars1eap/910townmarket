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
        boolean repairLayout,
        boolean adaptiveLayout,
        boolean contouredLayout,
        boolean chapterTwoLayout,
        boolean contourStreets,
        boolean civicTerrain,
        boolean sixRings,
        boolean gateTown,
        boolean civicCrossroads,
        boolean livedInTown,
        boolean terraceStreets,
        boolean ruralSettlements,
        boolean largeCity,
        boolean openCity,
        boolean streetNetwork,
        boolean settledCity,
        boolean neighborhoodInfill,
        boolean finishedEarthworks,
        boolean workingNeighborhoods
) {
    MarketTownHeightGrid(BlockPos origin, int step, int grid, int[] values, int[] ground, int extent,
                         Harbor harbor, boolean farmApproaches, boolean gradedStreets, boolean finishedRoads,
                         boolean connectedFrontages, boolean furnishedFrontages, boolean civicLayout,
                         boolean townHallLayout, boolean repairLayout, boolean adaptiveLayout, boolean contouredLayout,
                         boolean chapterTwoLayout, boolean contourStreets) {
        this(origin, step, grid, values, ground, extent, harbor, farmApproaches, gradedStreets, finishedRoads,
                connectedFrontages, furnishedFrontages, civicLayout, townHallLayout, repairLayout, adaptiveLayout,
                contouredLayout, chapterTwoLayout, contourStreets, false, false, false, false, false, false, false, false, false, false, false, false, false, false);
    }

    MarketTownHeightGrid withSixRings() {
        return new MarketTownHeightGrid(origin, step, grid, values, ground, extent, harbor, farmApproaches,
                gradedStreets, finishedRoads, connectedFrontages, furnishedFrontages, civicLayout, townHallLayout,
                repairLayout, adaptiveLayout, contouredLayout, chapterTwoLayout, contourStreets, true, true, false, false, false, false, false, false, false, false, false, false, false, false);
    }

    MarketTownHeightGrid withGateTown() {
        return new MarketTownHeightGrid(origin, step, grid, values, ground, extent, harbor, farmApproaches,
                gradedStreets, finishedRoads, connectedFrontages, furnishedFrontages, civicLayout, townHallLayout,
                repairLayout, adaptiveLayout, contouredLayout, chapterTwoLayout, contourStreets, true, false, true, false, false, false, false, false, false, false, false, false, false, false);
    }

    MarketTownHeightGrid withCivicCrossroads() {
        return new MarketTownHeightGrid(origin, step, grid, values, ground, extent, harbor, farmApproaches,
                gradedStreets, finishedRoads, connectedFrontages, furnishedFrontages, civicLayout, townHallLayout,
                repairLayout, adaptiveLayout, contouredLayout, chapterTwoLayout, contourStreets, true, false, true, true, false, false, false, false, false, false, false, false, false, false);
    }

    MarketTownHeightGrid withLivedInTown() {
        return new MarketTownHeightGrid(origin, step, grid, values, ground, extent, harbor, farmApproaches,
                gradedStreets, finishedRoads, connectedFrontages, furnishedFrontages, civicLayout, townHallLayout,
                repairLayout, adaptiveLayout, contouredLayout, chapterTwoLayout, contourStreets, true, false, true, true, true, false, false, false, false, false, false, false, false, false);
    }

    MarketTownHeightGrid withTerraceStreets() {
        return new MarketTownHeightGrid(origin, step, grid, values, ground, extent, harbor, farmApproaches,
                gradedStreets, finishedRoads, connectedFrontages, furnishedFrontages, civicLayout, townHallLayout,
                repairLayout, adaptiveLayout, contouredLayout, chapterTwoLayout, contourStreets, true, false, true, true, true, true, false, false, false, false, false, false, false, false);
    }

    MarketTownHeightGrid withRuralSettlements() {
        return new MarketTownHeightGrid(origin, step, grid, values, ground, extent, harbor, farmApproaches,
                gradedStreets, finishedRoads, connectedFrontages, furnishedFrontages, civicLayout, townHallLayout,
                repairLayout, adaptiveLayout, contouredLayout, chapterTwoLayout, contourStreets, true, false, true, true, true, true, true, false, false, false, false, false, false, false);
    }

    MarketTownHeightGrid withLargeCity() {
        return new MarketTownHeightGrid(origin, step, grid, values, ground, extent, harbor, farmApproaches,
                gradedStreets, finishedRoads, connectedFrontages, furnishedFrontages, civicLayout, townHallLayout,
                repairLayout, adaptiveLayout, contouredLayout, chapterTwoLayout, contourStreets,
                true, false, true, true, true, true, true, true, false, false, false, false, false, false);
    }

    MarketTownHeightGrid withOpenCity(Harbor port) {
        return new MarketTownHeightGrid(origin, step, grid, values, ground, extent, port, farmApproaches,
                gradedStreets, finishedRoads, connectedFrontages, furnishedFrontages, civicLayout, townHallLayout,
                repairLayout, adaptiveLayout, contouredLayout, chapterTwoLayout, contourStreets,
                true, false, true, true, true, true, true, true, true, false, false, false, false, false);
    }

    MarketTownHeightGrid withStreetNetwork() {
        return new MarketTownHeightGrid(origin, step, grid, values, ground, extent, harbor, farmApproaches,
                gradedStreets, finishedRoads, connectedFrontages, furnishedFrontages, civicLayout, townHallLayout,
                repairLayout, adaptiveLayout, contouredLayout, chapterTwoLayout, contourStreets,
                civicTerrain, sixRings, gateTown, civicCrossroads, livedInTown, terraceStreets, ruralSettlements,
                largeCity, openCity, true, false, false, false, false);
    }

    MarketTownHeightGrid withSettledCity() {
        return new MarketTownHeightGrid(origin, step, grid, values, ground, extent, harbor, farmApproaches,
                gradedStreets, finishedRoads, connectedFrontages, furnishedFrontages, civicLayout, townHallLayout,
                repairLayout, adaptiveLayout, contouredLayout, chapterTwoLayout, contourStreets,
                civicTerrain, sixRings, gateTown, civicCrossroads, livedInTown, terraceStreets, ruralSettlements,
                largeCity, openCity, true, true, false, false, false);
    }

    MarketTownHeightGrid withNeighborhoodInfill() {
        return new MarketTownHeightGrid(origin, step, grid, values, ground, extent, harbor, farmApproaches,
                gradedStreets, finishedRoads, connectedFrontages, furnishedFrontages, civicLayout, townHallLayout,
                repairLayout, adaptiveLayout, contouredLayout, chapterTwoLayout, contourStreets,
                civicTerrain, sixRings, gateTown, civicCrossroads, livedInTown, terraceStreets, ruralSettlements,
                largeCity, openCity, true, true, true, false, false);
    }

    MarketTownHeightGrid withFinishedEarthworks(boolean workingNeighborhoods) {
        return new MarketTownHeightGrid(origin, step, grid, values, ground, extent, harbor, farmApproaches,
                gradedStreets, finishedRoads, connectedFrontages, furnishedFrontages, civicLayout, townHallLayout,
                repairLayout, adaptiveLayout, contouredLayout, chapterTwoLayout, contourStreets,
                civicTerrain, sixRings, gateTown, civicCrossroads, livedInTown, terraceStreets, ruralSettlements,
                largeCity, openCity, true, true, true, true, workingNeighborhoods);
    }

    MarketTownHeightGrid withCivicTerrain() {
        return new MarketTownHeightGrid(origin, step, grid, values, ground, extent, harbor, farmApproaches,
                gradedStreets, finishedRoads, connectedFrontages, furnishedFrontages, civicLayout, townHallLayout,
                repairLayout, adaptiveLayout, contouredLayout, chapterTwoLayout, contourStreets, true, false, false, false, false, false, false, false, false, false, false, false, false, false);
    }

    MarketTownHeightGrid(BlockPos origin, int step, int grid, int[] values, int[] ground, int extent,
                         Harbor harbor, boolean farmApproaches, boolean gradedStreets, boolean finishedRoads,
                         boolean connectedFrontages, boolean furnishedFrontages, boolean civicLayout,
                         boolean townHallLayout, boolean repairLayout, boolean adaptiveLayout, boolean contouredLayout,
                         boolean chapterTwoLayout) {
        this(origin, step, grid, values, ground, extent, harbor, farmApproaches, gradedStreets, finishedRoads,
                connectedFrontages, furnishedFrontages, civicLayout, townHallLayout, repairLayout, adaptiveLayout,
                contouredLayout, chapterTwoLayout, false);
    }

    // Keep callers constructing a legacy terrain sample on the unchanged layout.
    MarketTownHeightGrid(BlockPos origin, int step, int grid, int[] values, int[] ground, int extent,
                         Harbor harbor, boolean farmApproaches, boolean gradedStreets, boolean finishedRoads,
                         boolean connectedFrontages, boolean furnishedFrontages, boolean civicLayout,
                         boolean townHallLayout, boolean repairLayout, boolean adaptiveLayout, boolean contouredLayout) {
        this(origin, step, grid, values, ground, extent, harbor, farmApproaches, gradedStreets, finishedRoads,
                connectedFrontages, furnishedFrontages, civicLayout, townHallLayout, repairLayout, adaptiveLayout,
                contouredLayout, false);
    }

    static final int STEP = 8;
    static final int EXTENT = 192;
    static final int DISTRICT_EXTENT = 248;
    static final int LEGACY_EXTENT = 272;
    static final int OLD_LANDSCAPE_EXTENT = 328;
    static final int LANDSCAPE_EXTENT = 504;

    // A footprint includes its center column, so the side is 2 * extent + 1.
    static final int TARGET_ADAPTIVE_EXTENT = 1000;
    static final int MIN_ADAPTIVE_EXTENT = 952;
    static final int MAX_NORMAL_EXTENT = 1048;
    static final int MAX_ADAPTIVE_EXTENT = 1248;

    static boolean validAdaptiveExtent(int extent) {
        return extent >= MIN_ADAPTIVE_EXTENT && extent <= MAX_ADAPTIVE_EXTENT && extent % STEP == 0;
    }

    double cityScale() {
        return adaptiveLayout ? adaptiveCityScale(extent) * (openCity ? 1.24 : 1.0) : 1.0;
    }

    static double adaptiveCityScale(int extent) {
        return 1.20 + (extent - MIN_ADAPTIVE_EXTENT) * 0.00125;
    }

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
        return extent == LANDSCAPE_EXTENT || adaptiveLayout;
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
