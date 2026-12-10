package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Immutable location lookup from the town's existing generation plan. No chunk reads. */
record TownRegionIndex(int northGate, int southGate, int marketFloor, boolean civicCrossroads,
                       List<BlockPos> northVillage, List<BlockPos> southVillage, MarketTownHeightGrid.Harbor harbor,
                       MarketTownHeightGrid ringTerrain) {
    TownRegionIndex(int northGate, int southGate, int marketFloor, boolean civicCrossroads,
                    List<BlockPos> northVillage, List<BlockPos> southVillage, MarketTownHeightGrid.Harbor harbor) {
        this(northGate, southGate, marketFloor, civicCrossroads, northVillage, southVillage, harbor, null);
    }
    TownRegionIndex {
        northVillage = northVillage.stream().map(BlockPos::immutable).toList();
        southVillage = southVillage.stream().map(BlockPos::immutable).toList();
    }

    static TownRegionIndex from(BlockPos origin, MarketTownHeightGrid terrain, Map<String, BlockPos> posts,
                                MarketTownHeightGrid.Harbor builtHarbor) {
        var north = new ArrayList<BlockPos>();
        var south = new ArrayList<BlockPos>();
        posts.forEach((role, pos) -> {
            boolean rural = role.startsWith("rural_home:") || role.startsWith("rural_service:")
                    || role.startsWith("rural_shelter:");
            if (rural) (pos.getZ() < origin.getZ() ? north : south).add(pos.subtract(origin));
        });
        boolean expanded = terrain != null && terrain.expanded();
        boolean landscaped = terrain != null && terrain.landscaped();
        return new TownRegionIndex(
                landscaped ? TownMarketTownBuilder.landscapeGate(terrain, true) : TownMarketTownBuilder.townGateZ(expanded, true),
                landscaped ? TownMarketTownBuilder.landscapeGate(terrain, false) : TownMarketTownBuilder.townGateZ(expanded, false),
                terrain == null ? origin.getY() : TownMarketTownBuilder.marketSquareFloor(terrain),
                terrain != null && terrain.civicCrossroads(), north, south, builtHarbor,
                terrain != null && (terrain.sixRings() || terrain.largeCity()) ? terrain : null);
    }

    TownRegion sample(int x, int y, int z, int surfaceY) {
        if (atHarbor(x, y, z)) return TownRegion.HARBOR;
        if (y >= surfaceY - 9 && y <= surfaceY + 22) {
            if (atGate(x, z, northGate)) return TownRegion.NORTH_GATE;
            if (atGate(x, z, southGate)) return TownRegion.SOUTH_GATE;
            if (nearVillage(x, z, northVillage)) return TownRegion.NORTH_VILLAGE;
            if (nearVillage(x, z, southVillage)) return TownRegion.SOUTH_VILLAGE;
        }
        boolean square = civicCrossroads ? Math.abs(x) <= 32 && z >= 32 && z <= 78
                : TownMarketTownBuilder.isMarketSquareColumn(x, z);
        if (square && y >= marketFloor - 8 && y <= marketFloor + 22) return TownRegion.MARKET;
        if (ringTerrain != null && y >= surfaceY - 9 && y <= surfaceY + 22) {
            double wall = TownMarketTownBuilder.terrainWallDistance(ringTerrain, x, z);
            if (wall <= 0) return switch (TownMarketTownBuilder.townRing(ringTerrain, x, z)) {
                case 1 -> TownRegion.INNER_CIVIC;
                case 2 -> TownRegion.INNER_RESIDENTIAL;
                default -> TownRegion.INNER_INDUSTRY;
            };
            int gate = z < 0 ? northGate : southGate;
            int distance = (z - gate) * Integer.signum(gate);
            if (distance >= 0 && distance <= TownMarketTownBuilder.outerRoadDistance(ringTerrain, gate)
                    && Math.abs(x - TownMarketTownBuilder.farmApproachX(ringTerrain, gate, z)) <= (ringTerrain.openCity() && distance <= TownMarketTownBuilder.outerBorderDistance(ringTerrain)
                        ? TownMarketTownBuilder.ruralHalfWidth(ringTerrain) : 88)) {
                if (distance <= TownMarketTownBuilder.fieldReach(ringTerrain)) return TownRegion.OUTER_FIELDS;
                if (distance <= TownMarketTownBuilder.outerBorderDistance(ringTerrain)) return TownRegion.OUTER_BORDER;
                return TownRegion.OUTER_ROAD;
            }
        }
        return TownRegion.NONE;
    }

    private static boolean atGate(int x, int z, int gate) {
        int outward = (z - gate) * Integer.signum(gate);
        return Math.abs(x) <= 22 && outward >= -10 && outward <= 31;
    }

    private static boolean nearVillage(int x, int z, List<BlockPos> posts) {
        for (var post : posts) {
            long dx = x - post.getX(), dz = z - post.getZ();
            if (dx * dx + dz * dz <= 34 * 34) return true;
        }
        return false;
    }

    private boolean atHarbor(int x, int y, int z) {
        if (harbor == null || y < harbor.waterY() - 3 || y > harbor.waterY() + 23) return false;
        int dx = x - harbor.x(), dz = z - harbor.z();
        var seaward = harbor.seaward();
        var across = seaward.getClockWise();
        int length = dx * seaward.getStepX() + dz * seaward.getStepZ();
        int width = dx * across.getStepX() + dz * across.getStepZ();
        return length >= -14 && length <= 35 && Math.abs(width) <= 13 || harbor.inGateLane(x, z);
    }
}
