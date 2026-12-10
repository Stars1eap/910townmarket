package com.starsleap.townmarket;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkGenerator;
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
import java.util.function.IntBinaryOperator;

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
                ChunkPos center = MarketTownPlacement.sourceChunk(state, context.chunkGenerator().getOrigin(state));
                if (center == null) return Optional.empty();
                var terrain = new TerrainSource(context.chunkGenerator(), state, context.heightAccessor());
                if (MarketTownPlacement.usesLandscape(state)) {
                    BlockPos origin = MarketTownPlacement.landscapeSite(state);
                    return Optional.of(new Site(center, sampleHeightGrid(terrain, origin,
                            MarketTownPlacement.landscapeExtent(state), true,
                            MarketTownPlacement.usesCivicLayout(state), MarketTownPlacement.usesTownHallLayout(state),
                            MarketTownPlacement.usesRepairLayout(state), MarketTownPlacement.usesAdaptiveLayout(state),
                            MarketTownPlacement.usesContouredLayout(state), MarketTownPlacement.usesChapterTwoLayout(state),
                            MarketTownPlacement.usesContourStreets(state), MarketTownPlacement.usesOpenCity(state))));
                }
                boolean expanded = MarketTownPlacement.usesExpandedDistricts(state);
                BlockPos origin = findLocalSite(context, center, expanded);
                int extent = expanded ? MarketTownHeightGrid.DISTRICT_EXTENT : MarketTownHeightGrid.EXTENT;
                return Optional.ofNullable(origin).map(pos -> new Site(center, sampleHeightGrid(terrain, pos, extent, MarketTownPlacement.usesGradedStreets(state), false, false, false, false, false, false, false, false)));
            });
        }
        if (site.isEmpty()) {
            return Optional.empty();
        }
        MarketTownHeightGrid heights = MarketTownPlacement.usesFinishedEarthworks(context.randomState())
                ? site.get().heights().withFinishedEarthworks(MarketTownPlacement.usesWorkingNeighborhoods(context.randomState())) : MarketTownPlacement.usesNeighborhoodInfill(context.randomState())
                ? site.get().heights().withNeighborhoodInfill() : MarketTownPlacement.usesSettledCity(context.randomState())
                ? site.get().heights().withSettledCity() : MarketTownPlacement.usesStreetNetwork(context.randomState())
                ? site.get().heights().withStreetNetwork() : MarketTownPlacement.usesOpenCity(context.randomState())
                ? site.get().heights() : MarketTownPlacement.usesLargeCity(context.randomState())
                ? site.get().heights().withLargeCity() : MarketTownPlacement.usesRuralSettlements(context.randomState())
                ? site.get().heights().withRuralSettlements() : MarketTownPlacement.usesTerraceStreets(context.randomState())
                ? site.get().heights().withTerraceStreets() : MarketTownPlacement.usesLivedInTown(context.randomState())
                ? site.get().heights().withLivedInTown() : MarketTownPlacement.usesCivicCrossroads(context.randomState())
                ? site.get().heights().withCivicCrossroads() : MarketTownPlacement.usesGateTown(context.randomState())
                ? site.get().heights().withGateTown() : MarketTownPlacement.usesSixRings(context.randomState())
                ? site.get().heights().withSixRings()
                : MarketTownPlacement.usesCivicTerrain(context.randomState())
                ? site.get().heights().withCivicTerrain() : site.get().heights();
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

    static MarketTownHeightGrid sampleOpenCity(ChunkGenerator generator, RandomState state, LevelHeightAccessor height,
                                               BlockPos origin, int extent) {
        return sampleHeightGrid(new TerrainSource(generator, state, height), origin, extent,
                true, true, true, true, true, true, true, true, true);
    }

    private static MarketTownHeightGrid sampleHeightGrid(
            TerrainSource source,
            BlockPos origin,
            int extent,
            boolean gradedStreets,
            boolean civicLayout,
            boolean townHallLayout,
            boolean repairLayout,
            boolean adaptiveLayout,
            boolean contouredLayout,
            boolean chapterTwoLayout,
            boolean contourStreets, boolean openCity
    ) {
        int span = extent * 2;
        int step = adaptiveLayout ? 2 * MarketTownHeightGrid.STEP : MarketTownHeightGrid.STEP;
        int grid = span / step + 1;
        int[] values = new int[grid * grid];
        int[] ground = new int[grid * grid];
        int minX = origin.getX() - extent;
        int minZ = origin.getZ() - extent;
        for (int z = 0; z < grid; z++) {
            for (int x = 0; x < grid; x++) {
                int worldX = minX + x * step;
                int worldZ = minZ + z * step;
                int y = source.surface(worldX, worldZ);
                int index = z * grid + x;
                values[index] = y;
                ground[index] = y < source.seaLevel()
                        ? source.ground(worldX, worldZ) : y;
            }
        }
        var terrain = new MarketTownHeightGrid(origin, step, grid, values, ground, extent, null, false, false, false, false, false, false, false, repairLayout, adaptiveLayout, contouredLayout, chapterTwoLayout, contourStreets);
        if (openCity) {
            var city = new MarketTownHeightGrid(origin, step, grid, values, ground, extent, null, true, gradedStreets,
                    true, true, true, civicLayout, townHallLayout, repairLayout, adaptiveLayout, contouredLayout,
                    chapterTwoLayout, contourStreets).withOpenCity(null);
            return city.withOpenCity(findHarbor(source, city));
        }
        return terrain.expanded() ? new MarketTownHeightGrid(origin, step, grid, values, ground, extent,
                findHarbor(source, terrain), true, gradedStreets, terrain.wide(), terrain.wide() && gradedStreets,
                terrain.wide() && gradedStreets, civicLayout, townHallLayout, repairLayout, adaptiveLayout, contouredLayout, chapterTwoLayout, contourStreets) : terrain;
    }

    private static MarketTownHeightGrid.Harbor findHarbor(TerrainSource source, MarketTownHeightGrid terrain) {
        BlockPos origin = terrain.origin();
        int sea = source.seaLevel();
        int waterY = sea - 1;
        record Candidate(MarketTownHeightGrid.Harbor harbor, boolean ocean, double score) {
        }
        var candidates = new ArrayList<Candidate>();
        var biomes = source.biomeResolver();
        int shoreSearch = terrain.contouredLayout() ? Math.min(384, (TownMarketTownBuilder.adaptiveGateDistance(terrain.extent()) + 43) & ~3)
                : terrain.wide() ? 252 : 192;
        for (int x = -shoreSearch; x <= shoreSearch; x += 4) {
            for (int z = -shoreSearch; z <= shoreSearch; z += 4) {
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
                    boolean nearExpandedShore = Math.max(Math.abs(x), Math.abs(z)) > 192;
                    if (!clear || approachWall > 12 && (Math.abs(x) > 92 || nearExpandedShore)
                            || TownMarketTownBuilder.harborConflictsWithTower(terrain, x, z, direction)) {
                        continue;
                    }
                    int gate = terrain.repairLayout() && approachWall < -10
                            ? TownMarketTownBuilder.findWaterGate(terrain, x, z, waterY, direction) : 0;
                    // Shift the ocean check beyond the wall instead of rejecting an
                    // enclosed-looking inner bay before checking its mouth.
                    BlockPos ocean = shore.relative(direction, gate > 0 ? Math.max(49, gate + 20) : 49);
                    boolean openSea = isOcean(biomes, ocean.getX(), waterY, ocean.getZ())
                            && (!terrain.landscaped() || openOcean(biomes,
                            gate > 0 ? shore.relative(direction, gate - 29) : shore, direction, waterY));
                    if (!openSea) {
                        if (!terrain.contouredLayout()) continue;
                        int out = Math.max(46, gate + 18);
                        if (!TownWaterReach.openLake((length, width) -> {
                            var cell = shore.relative(direction, length).relative(side, width);
                            return terrain.surfaceY(cell.getX(), cell.getZ()) == waterY
                                    ? terrain.waterDepth(cell.getX(), cell.getZ()) : 0;
                        }, out, 9)) continue;
                    }
                    double frontage = Math.min(Math.abs(x) + 18, Math.abs(Math.abs(x) - 46));
                    if (approachWall > 0) frontage = Math.abs(x) + 45;
                    if (wall >= -8) frontage += 5;
                    var harbor = new MarketTownHeightGrid.Harbor(x, z, waterY, direction, gate);
                    int shipRoom = terrain.landscaped() && TownMarketTownBuilder.harborShipSide(terrain, harbor) == 0 ? 60 : 0;
                    var seaBiome = biomes.getNoiseBiome(QuartPos.fromBlock(ocean.getX()), QuartPos.fromBlock(waterY), QuartPos.fromBlock(ocean.getZ()));
                    boolean lightWater = seaBiome.is(Biomes.WARM_OCEAN) || seaBiome.is(Biomes.LUKEWARM_OCEAN)
                            || seaBiome.is(Biomes.DEEP_LUKEWARM_OCEAN);
                    candidates.add(new Candidate(harbor, openSea, frontage + Math.abs(landY - sea - 1) * 3
                            + Math.hypot(x, z) * 0.15 + (gate > 0 ? -200 : shipRoom) - (terrain.adaptiveLayout() && lightWater ? 18 : 0)));
                }
            }
        }
        candidates.sort(Comparator.comparing(Candidate::ocean).reversed().thenComparingDouble(Candidate::score));
        var verifiedDepths = new java.util.HashMap<Long, Integer>();
        for (Candidate candidate : candidates) {
            var harbor = candidate.harbor();
            BlockPos shore = origin.offset(harbor.x(), 0, harbor.z());
            var berth = terrain.adaptiveLayout() ? TownMarketTownBuilder.adaptiveShipBerth(terrain, harbor) : null;
            if (terrain.adaptiveLayout() && berth == null) continue;
            boolean clear = true;
            if (berth != null) {
                for (int length = berth.distance() - 20; length <= berth.distance() + 20 && clear; length += 5) {
                    for (int width : new int[]{-8, 0, 8}) {
                        var pos = shore.relative(harbor.seaward(), length)
                                .relative(harbor.seaward().getClockWise(), width + 25 * berth.side());
                        if (source.surface(pos.getX(), pos.getZ()) != waterY
                                || source.ground(pos.getX(), pos.getZ()) > waterY - 5) clear = false;
                    }
                }
            }
            for (int length = 15; length <= (terrain.landscaped() ? 49 : 34) && clear; length += 3) {
                for (int width = -12; width <= 12 && clear; width += 3) {
                    var pos = shore.relative(harbor.seaward(), length).relative(harbor.seaward().getClockWise(), width);
                    clear = source.surface(pos.getX(), pos.getZ()) == waterY
                            && source.ground(pos.getX(), pos.getZ()) <= waterY - 2;
                }
            }
            if (harbor.innerBay()) {
                int length = harbor.waterGate();
                for (int d = Math.min(29, length - 13); d <= length + 14 && clear; d++) {
                    for (int w = -5; w <= 5 && clear; w++) {
                        BlockPos pos = shore.relative(harbor.seaward(), d).relative(harbor.seaward().getClockWise(), w);
                        clear = source.surface(pos.getX(), pos.getZ()) == waterY
                                && source.ground(pos.getX(), pos.getZ()) <= waterY - 2;
                    }
                }
            }
            if (clear && terrain.contouredLayout()) {
                var direction = harbor.seaward();
                var across = direction.getClockWise();
                int out = Math.max(46, harbor.waterGate() + 18);
                IntBinaryOperator depth = (length, width) -> {
                    var p = shore.relative(direction, length).relative(across, width);
                    int x = p.getX(), z = p.getZ();
                    return verifiedDepths.computeIfAbsent(ChunkPos.pack(x, z), k -> source.surface(x, z) == waterY
                            ? waterY - source.ground(x, z) : 0);
                };
                clear = TownWaterReach.navigable(depth, 26, out + 30, 1)
                        && (candidate.ocean() || TownWaterReach.openLake(depth, out, 6));
            }
            if (clear) return harbor;
        }
        return null;
    }

    record LandscapeSite(BlockPos origin, int extent) {}

    static int adaptiveExtent(int usablePercent, int relief, int requiredCoastExtent) {
        int nominal = MarketTownHeightGrid.TARGET_ADAPTIVE_EXTENT
                + (97 - Math.clamp(usablePercent, 72, 100)) * 2
                + Math.clamp(relief, 4, 28) - 8;
        int step = MarketTownHeightGrid.STEP;
        int normal = Math.clamp(Math.floorDiv(nominal + step / 2, step) * step,
                MarketTownHeightGrid.MIN_ADAPTIVE_EXTENT, MarketTownHeightGrid.MAX_NORMAL_EXTENT);
        // Reserve only the distance actually needed, rounding up to the next grid boundary.
        int coast = Math.clamp(requiredCoastExtent, 0, MarketTownHeightGrid.MAX_ADAPTIVE_EXTENT);
        return Math.max(normal, Math.ceilDiv(coast, step) * step);
    }

    static int surveyAdaptiveExtent(IntBinaryOperator terrain, BlockPos origin, int sea, int usablePercent, int relief) {
        int ordinary = adaptiveExtent(usablePercent, relief, 0);
        int minimum = ordinary;
        // The outer streets exit the north and south gates. A shoreline on a side without an
        // approach is not a reason to enlarge the whole town.
        for (int direction : new int[]{-1, 1}) {
            // First rule out a closer dry shoulder that the road can already reach.
            if (findApproachLanding(terrain, origin, sea, direction, ordinary - 56, ordinary - 8) != 0) continue;
            int shore = findApproachLanding(terrain, origin, sea, direction, ordinary, MarketTownHeightGrid.MAX_ADAPTIVE_EXTENT - 8);
            if (shore != 0) minimum = Math.max(minimum, shore + 8);
        }
        return adaptiveExtent(usablePercent, relief, minimum);
    }

    private static int findApproachLanding(IntBinaryOperator terrain, BlockPos origin, int sea,
                                           int direction, int firstRow, int lastRow) {
        final int[] offsets = {0, -20, 20, -40, 40, -60, 60, -80, 80};
        for (int distance = firstRow; distance <= lastRow; distance += MarketTownHeightGrid.STEP) {
            int z = origin.getZ() + direction * distance;
            for (int offset : offsets) {
                int x = origin.getX() + offset;
                int y = terrain.applyAsInt(x, z);
                if (y < sea) continue;
                boolean dry = true;
                for (int dx : new int[]{-7, 0, 7}) {
                    for (int dz : new int[]{-7, 0, 7}) {
                        int shoulder = terrain.applyAsInt(x + dx, z + dz);
                        if (shoulder < sea || Math.abs(shoulder - y) > 5) dry = false;
                    }
                }
                if (dry) return distance;
            }
        }
        return 0;
    }

    static LandscapeSite selectLandscapeSite(ServerLevel level) {
        return selectLandscapeSite(level.getChunkSource().getGenerator(), level.getChunkSource().randomState(), level, level.getSeed());
    }

    static LandscapeSite selectLandscapeSite(ChunkGenerator generator, RandomState state, LevelHeightAccessor height, long seed) {
        var source = new TerrainSource(generator, state, height);
        ChunkPos spawn = generator.getOrigin(state);
        var biomes = source.biomeResolver();
        int sea = source.seaLevel();
        return new MarketTownSiteSearch(source::surface, (x, z) -> {
            var biome = biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(sea), QuartPos.fromBlock(z));
            return biome.is(Biomes.PLAINS) || biome.is(Biomes.SUNFLOWER_PLAINS) || biome.is(Biomes.MEADOW);
        }, (x, z) -> isOcean(biomes, x, sea - 1, z), spawn.getMinBlockX() + 8, spawn.getMinBlockZ() + 8, sea, height.getMaxY() - 96).select(seed);
    }

    private static boolean isOcean(BiomeResolver biomes, int x, int y, int z) {
        return biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z)).is(BiomeTags.IS_OCEAN);
    }

    private static boolean openOcean(BiomeResolver biomes, BlockPos shore, Direction seaward, int y) {
        int hits = 0;
        for (int length : new int[]{53, 72, 96}) {
            for (int offset : new int[]{-16, 0, 16}) {
                BlockPos point = shore.relative(seaward, length).relative(seaward.getClockWise(), offset);
                if (isOcean(biomes, point.getX(), y, point.getZ())) hits++;
            }
        }
        return hits >= 7;
    }

    private record TerrainSource(ChunkGenerator generator, RandomState randomState, LevelHeightAccessor height) {
        int surface(int x, int z) {
            return generator.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, height, randomState);
        }

        int ground(int x, int z) {
            return generator.getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, height, randomState);
        }

        int seaLevel() {
            return generator.getSeaLevel();
        }

        BiomeResolver biomeResolver() {
            return generator.getBiomeSource().createResolver(randomState.createClimateSampler(SamplerContext.EMPTY_UNCACHED));
        }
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
