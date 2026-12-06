package com.starsleap.townmarket;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Optional;
import java.util.Map;
import java.util.WeakHashMap;

public final class MarketOutpostStructure extends Structure {
    private static final int SITE_STEP = 32;
    private static final int SITE_SEARCH = 384;
    private static final int SITE_RADIUS = 128;
    public static final MapCodec<MarketOutpostStructure> CODEC =
            simpleCodec(MarketOutpostStructure::new);
    private final Map<RandomState, Optional<Site>> plannedSites = new WeakHashMap<>();

    public MarketOutpostStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        Optional<Site> site;
        synchronized (plannedSites) {
            site = plannedSites.computeIfAbsent(context.randomState(), state -> {
                ChunkPos center = context.chunkGenerator().getOrigin(state);
                boolean expanded = MarketTownPlacement.usesExpandedDistricts(state);
                BlockPos origin = findLocalSite(context, center, expanded);
                int extent = expanded ? MarketTownHeightGrid.DISTRICT_EXTENT : MarketTownHeightGrid.EXTENT;
                return Optional.ofNullable(origin).map(pos -> new Site(center, sampleHeightGrid(context, pos, extent)));
            });
        }
        if (site.isEmpty()) {
            return Optional.empty();
        }
        MarketTownHeightGrid heights = site.get().heights();
        ChunkPos source = context.chunkPos();
        BoundingBox bounds = MarketTownPlacement.tileBounds(source,
                context.heightAccessor().getMinY(), context.heightAccessor().getMaxY());
        int extent = heights.extent();
        BlockPos origin = heights.origin();
        if (!source.equals(site.get().anchor()) && !bounds.intersects(origin.getX() - extent, origin.getZ() - extent,
                origin.getX() + extent, origin.getZ() + extent)) {
            return Optional.empty();
        }
        BlockPos sample = new BlockPos(source.getMinBlockX() + 8,
                context.chunkGenerator().getSeaLevel(), source.getMinBlockZ() + 8);
        return Optional.of(new GenerationStub(
                sample,
                builder -> builder.addPiece(new MarketOutpostPiece(origin, heights, bounds))
        ));
    }

    private static MarketTownHeightGrid sampleHeightGrid(
            GenerationContext context,
            BlockPos origin,
            int extent
    ) {
        int span = extent * 2;
        int step = MarketTownHeightGrid.STEP;
        int grid = span / step + 1;
        int[] values = new int[grid * grid];
        int[] ground = new int[grid * grid];
        int minX = origin.getX() - extent;
        int minZ = origin.getZ() - extent;
        for (int z = 0; z < grid; z++) {
            for (int x = 0; x < grid; x++) {
                int worldX = minX + x * step;
                int worldZ = minZ + z * step;
                int y = sample(context, worldX, worldZ, Heightmap.Types.WORLD_SURFACE_WG);
                int index = z * grid + x;
                values[index] = y;
                ground[index] = y < context.chunkGenerator().getSeaLevel()
                        ? sample(context, worldX, worldZ, Heightmap.Types.OCEAN_FLOOR_WG) : y;
            }
        }
        var terrain = new MarketTownHeightGrid(origin, step, grid, values, ground, extent, null, false);
        return terrain.expanded() ? new MarketTownHeightGrid(origin, step, grid, values, ground, extent,
                findHarbor(context, terrain), true) : terrain;
    }

    private static MarketTownHeightGrid.Harbor findHarbor(GenerationContext context, MarketTownHeightGrid terrain) {
        BlockPos origin = terrain.origin();
        int sea = context.chunkGenerator().getSeaLevel();
        int waterY = sea - 1;
        record Candidate(MarketTownHeightGrid.Harbor harbor, double score) {
        }
        var candidates = new ArrayList<Candidate>();
        var biomes = context.biomeSource().createResolver(
                context.randomState().createClimateSampler(SamplerContext.EMPTY_UNCACHED));
        for (int x = -192; x <= 192; x += 4) {
            for (int z = -192; z <= 192; z += 4) {
                double wall = TownMarketTownBuilder.terrainWallDistance(terrain, x, z);
                if (Math.hypot(x, z) < 75 || Math.abs(x) < 46 && z > -78 && z < 95) {
                    continue;
                }
                BlockPos shore = origin.offset(x, 0, z);
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    BlockPos approach = shore.relative(direction, -12);
                    int landY = terrain.surfaceY(approach.getX(), approach.getZ());
                    if (terrain.waterDepth(approach.getX(), approach.getZ()) != 0 || landY < sea || landY > sea + 10) {
                        continue;
                    }
                    BlockPos mooring = shore.relative(direction, 21);
                    if (terrain.waterDepth(mooring.getX(), mooring.getZ()) < 4) {
                        continue;
                    }
                    Direction side = direction.getClockWise();
                    boolean clear = true;
                    for (int distance : new int[]{15, 22, 29, 35}) {
                        for (int offset : new int[]{-12, 0, 12}) {
                            BlockPos water = shore.relative(direction, distance).relative(side, offset);
                            clear &= terrain.waterDepth(water.getX(), water.getZ()) >= 2
                                    && terrain.surfaceY(water.getX(), water.getZ()) == waterY;
                        }
                    }
                    double approachWall = TownMarketTownBuilder.terrainWallDistance(terrain,
                            approach.getX() - origin.getX(), approach.getZ() - origin.getZ());
                    if (!clear || approachWall > 12 && Math.abs(x) > 92
                            || TownMarketTownBuilder.harborConflictsWithTower(terrain, x, z, direction)) {
                        continue;
                    }
                    BlockPos ocean = shore.relative(direction, 49);
                    if (!biomes.getNoiseBiome(QuartPos.fromBlock(ocean.getX()), QuartPos.fromBlock(sea - 1),
                            QuartPos.fromBlock(ocean.getZ())).is(BiomeTags.IS_OCEAN)) {
                        continue;
                    }
                    double frontage = Math.min(Math.abs(x) + 18, Math.abs(Math.abs(x) - 46));
                    if (approachWall > 0) frontage = Math.abs(x) + 45;
                    if (wall >= -8) frontage += 5;
                    candidates.add(new Candidate(new MarketTownHeightGrid.Harbor(x, z, waterY, direction),
                            frontage + Math.abs(landY - sea - 1) * 3 + Math.hypot(x, z) * 0.15));
                }
            }
        }
        candidates.sort(Comparator.comparingDouble(Candidate::score));
        for (Candidate candidate : candidates) {
            var harbor = candidate.harbor();
            BlockPos shore = origin.offset(harbor.x(), 0, harbor.z());
            boolean clear = true;
            for (int length = 15; length <= 34 && clear; length += 3) {
                for (int width = -12; width <= 12 && clear; width += 3) {
                    var pos = shore.relative(harbor.seaward(), length).relative(harbor.seaward().getClockWise(), width);
                    clear = sample(context, pos.getX(), pos.getZ(), Heightmap.Types.WORLD_SURFACE_WG) == waterY
                            && sample(context, pos.getX(), pos.getZ(), Heightmap.Types.OCEAN_FLOOR_WG) <= waterY - 2;
                }
            }
            if (clear) return harbor;
        }
        return null;
    }

    private static BlockPos findLocalSite(GenerationContext context, ChunkPos center, boolean expanded) {
        int baseX = center.getMinBlockX() + 8;
        int baseZ = center.getMinBlockZ() + 8;
        int sea = context.chunkGenerator().getSeaLevel();
        int minY = context.heightAccessor().getMinY();
        int siteRadius = expanded ? 160 : SITE_RADIUS;
        int extent = SITE_SEARCH + siteRadius;
        int side = extent * 2 / SITE_STEP + 1;
        int[][] ground = new int[side][side];
        for (int ix = 0; ix < side; ix++) {
            for (int iz = 0; iz < side; iz++) {
                ground[ix][iz] = sample(context, baseX + ix * SITE_STEP - extent,
                        baseZ + iz * SITE_STEP - extent, Heightmap.Types.OCEAN_FLOOR_WG);
            }
        }
        int radius = siteRadius / SITE_STEP;
        BlockPos best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int ix = radius; ix < side - radius; ix++) {
            for (int iz = radius; iz < side - radius; iz++) {
                int y = ground[ix][iz];
                if (y < sea - 1 || y <= minY + 4) {
                    continue;
                }
                int dryCenter = 0;
                int dryDistrict = 0;
                double score = 0;
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        int distance = dx * dx + dz * dz;
                        if (distance > radius * radius) {
                            continue;
                        }
                        int height = ground[ix + dx][iz + dz];
                        boolean core = Math.abs(dx) <= 2 && dz >= -2 && dz <= 2;
                        if (height >= sea - 1) {
                            dryDistrict++;
                            if (core) {
                                dryCenter++;
                            }
                            score += (core ? 5.0 : 2.0) - Math.min(32, Math.abs(height - y)) * 0.075;
                        } else if (core) {
                            score -= 16;
                        } else {
                            score -= expanded ? 7.0 : 2.5;
                        }
                    }
                }
                int x = ix * SITE_STEP - extent;
                int z = iz * SITE_STEP - extent;
                for (int gate : new int[]{TownMarketTownBuilder.townGateZ(expanded, true), TownMarketTownBuilder.townGateZ(expanded, false)}) {
                    int gateZ = iz + Math.round(gate / (float) SITE_STEP);
                    if (ground[ix][gateZ] < sea - 1) {
                        score -= 45;
                    }
                }
                if (expanded && dryDistrict < 62) {
                    score -= (62 - dryDistrict) * 5.0;
                }
                score -= Math.hypot(x, z) / 34;
                if (dryCenter >= 22 && score > bestScore) {
                    best = new BlockPos(baseX + x, y, baseZ + z);
                    bestScore = score;
                }
            }
        }
        return best;
    }

    private static int sample(GenerationContext context, int x, int z, Heightmap.Types type) {
        return context.chunkGenerator().getFirstOccupiedHeight(x, z, type,
                context.heightAccessor(), context.randomState());
    }

    private record Site(ChunkPos anchor, MarketTownHeightGrid heights) {
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.MARKET_TOWN_TYPE.get();
    }
}
