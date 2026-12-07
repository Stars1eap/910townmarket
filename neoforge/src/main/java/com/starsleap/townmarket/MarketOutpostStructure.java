package com.starsleap.townmarket;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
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

public final class MarketOutpostStructure extends Structure {
    private static final int SITE_STEP = 32;
    private static final int SITE_SEARCH = 384;
    private static final int SITE_RADIUS = 128;
    private static final int PREFERRED_SITE_LIMIT = 5350;
    private static final int MIN_SPAWN_CLEARANCE = 4000;
    // Level.Load precedes world spawn selection. Vanilla tries positions in the
    // 11-by-11 chunk square around the generator origin before falling back there.
    private static final int INITIAL_SPAWN_MARGIN = 128;
    private static final int MAX_SITE_LIMIT = 6800;
    private static final int LANDSCAPE_SITE_STEP = 240;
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
                            MarketTownPlacement.usesWideLandscape(state) ? MarketTownHeightGrid.LANDSCAPE_EXTENT
                                    : MarketTownHeightGrid.OLD_LANDSCAPE_EXTENT, true,
                            MarketTownPlacement.usesCivicLayout(state), MarketTownPlacement.usesTownHallLayout(state),
                            MarketTownPlacement.usesRepairLayout(state))));
                }
                boolean expanded = MarketTownPlacement.usesExpandedDistricts(state);
                BlockPos origin = findLocalSite(context, center, expanded);
                int extent = expanded ? MarketTownHeightGrid.DISTRICT_EXTENT : MarketTownHeightGrid.EXTENT;
                return Optional.ofNullable(origin).map(pos -> new Site(center, sampleHeightGrid(terrain, pos, extent, MarketTownPlacement.usesGradedStreets(state), false, false, false)));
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
            TerrainSource source,
            BlockPos origin,
            int extent,
            boolean gradedStreets,
            boolean civicLayout,
            boolean townHallLayout,
            boolean repairLayout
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
                int y = source.surface(worldX, worldZ);
                int index = z * grid + x;
                values[index] = y;
                ground[index] = y < source.seaLevel()
                        ? source.ground(worldX, worldZ) : y;
            }
        }
        var terrain = new MarketTownHeightGrid(origin, step, grid, values, ground, extent, null, false, false, false, false, false, false, false, repairLayout);
        return terrain.expanded() ? new MarketTownHeightGrid(origin, step, grid, values, ground, extent,
                findHarbor(source, terrain), true, gradedStreets, terrain.wide(), terrain.wide() && gradedStreets,
                terrain.wide() && gradedStreets, civicLayout, townHallLayout, repairLayout) : terrain;
    }

    private static MarketTownHeightGrid.Harbor findHarbor(TerrainSource source, MarketTownHeightGrid terrain) {
        BlockPos origin = terrain.origin();
        int sea = source.seaLevel();
        int waterY = sea - 1;
        record Candidate(MarketTownHeightGrid.Harbor harbor, double score) {
        }
        var candidates = new ArrayList<Candidate>();
        var biomes = source.biomeResolver();
        int shoreSearch = terrain.wide() ? 252 : 192;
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
                    if (!isOcean(biomes, ocean.getX(), waterY, ocean.getZ())
                            || terrain.landscaped() && !openOcean(biomes, gate > 0 ? shore.relative(direction, gate - 29) : shore, direction, waterY)) {
                        continue;
                    }
                    double frontage = Math.min(Math.abs(x) + 18, Math.abs(Math.abs(x) - 46));
                    if (approachWall > 0) frontage = Math.abs(x) + 45;
                    if (wall >= -8) frontage += 5;
                    var harbor = new MarketTownHeightGrid.Harbor(x, z, waterY, direction, gate);
                    int shipRoom = terrain.landscaped() && TownMarketTownBuilder.harborShipSide(terrain, harbor) == 0 ? 60 : 0;
                    candidates.add(new Candidate(harbor,
                            frontage + Math.abs(landY - sea - 1) * 3 + Math.hypot(x, z) * 0.15 + (gate > 0 ? -200 : shipRoom)));
                }
            }
        }
        candidates.sort(Comparator.comparingDouble(Candidate::score));
        for (Candidate candidate : candidates) {
            var harbor = candidate.harbor();
            BlockPos shore = origin.offset(harbor.x(), 0, harbor.z());
            boolean clear = true;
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
            if (clear) return harbor;
        }
        return null;
    }

    static BlockPos selectLandscapeSite(ServerLevel level) {
        var source = new TerrainSource(level.getChunkSource().getGenerator(), level.getChunkSource().randomState(), level);
        ChunkPos spawnChunk = source.generator().getOrigin(source.randomState());
        int spawnX = spawnChunk.getMinBlockX() + 8;
        int spawnZ = spawnChunk.getMinBlockZ() + 8;
        var random = RandomSource.create(level.getSeed() ^ 0x91070A1L);
        BiomeResolver biomes = source.biomeResolver();
        int sea = source.seaLevel();
        var candidates = new ArrayList<LandscapeCandidate>();
        int phaseX = random.nextInt(LANDSCAPE_SITE_STEP);
        int phaseZ = random.nextInt(LANDSCAPE_SITE_STEP);
        for (int dx = -MAX_SITE_LIMIT + phaseX; dx <= MAX_SITE_LIMIT; dx += LANDSCAPE_SITE_STEP) {
            for (int dz = -MAX_SITE_LIMIT + phaseZ; dz <= MAX_SITE_LIMIT; dz += LANDSCAPE_SITE_STEP) {
                double distance = Math.hypot(dx, dz);
                int x = spawnX + dx;
                int z = spawnZ + dz;
                if (distance > MAX_SITE_LIMIT || TownTerritory.distanceTo(x, z,
                        MarketTownHeightGrid.LANDSCAPE_EXTENT, spawnX, spawnZ)
                        < MIN_SPAWN_CLEARANCE + INITIAL_SPAWN_MARGIN || isOcean(biomes, x, sea, z)) continue;
                int oceanSides = 0;
                for (Direction side : new Direction[]{Direction.EAST, Direction.WEST, Direction.NORTH, Direction.SOUTH}) {
                    int sideX = side.getStepX();
                    int sideZ = side.getStepZ();
                    if (isOcean(biomes, x + sideX * 264, sea, z + sideZ * 264)
                            && isOcean(biomes, x + sideX * 416, sea, z + sideZ * 416)) {
                        oceanSides += side.getAxis() == Direction.Axis.X ? 24 : 13;
                    }
                }
                var biome = biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(sea), QuartPos.fromBlock(z));
                boolean plains = biome.is(Biomes.PLAINS) || biome.is(Biomes.SUNFLOWER_PLAINS);
                double score = oceanSides + (plains ? 9 : 0) + random.nextDouble() * 12
                        - Math.max(0, distance - PREFERRED_SITE_LIMIT) * 0.021;
                candidates.add(new LandscapeCandidate(x, z, distance, score, oceanSides > 0));
            }
        }
        candidates.sort(Comparator.comparingDouble(LandscapeCandidate::score).reversed());
        BlockPos fallback = null;
        double best = Double.NEGATIVE_INFINITY;
        int surveyedCoasts = 0;
        int checked = 0;
        for (LandscapeCandidate candidate : candidates) {
            if (++checked > 240) break;
            if (candidate.distance() > PREFERRED_SITE_LIMIT && fallback != null
                    && !candidate.coastal()) continue;
            int x = candidate.x();
            int z = candidate.z();
            int y = source.surface(x, z);
            if (y < sea || y > source.height().getMaxY() - 100) continue;
            int dry = 0;
            int difference = 0;
            int min = y;
            int max = y;
            for (int dz = -216; dz <= 216; dz += 72) {
                for (int dx = -144; dx <= 144; dx += 72) {
                    int local = source.surface(x + dx, z + dz);
                    if (local >= sea) dry++;
                    min = Math.min(min, local);
                    max = Math.max(max, local);
                    difference += Math.abs(local - y);
                }
            }
            if (dry < 28 || max - min > 38 || max - y > 27 || y - min > 27) continue;
            int prior = source.surface(x, z - 320);
            boolean steepSpine = false;
            for (int dz = -288; dz <= 320; dz += 32) {
                int row = source.surface(x, z + dz);
                if (Math.abs(row - prior) > 15 || Math.abs(row - y) > 34) {
                    steepSpine = true;
                    break;
                }
                prior = row;
            }
            if (steepSpine || source.surface(x, z - 211) < sea || source.surface(x, z + 211) < sea) continue;
            BlockPos site = new BlockPos(x, y, z);
            double score = dry * 1.5 - difference * 0.05 - (max - min) * 0.5 - Math.max(0, y - sea - 35) * 0.3
                    - Math.max(0, candidate.distance() - PREFERRED_SITE_LIMIT) * 0.02;
            if (score > best) {
                best = score;
                fallback = site;
            }
            if (candidate.coastal() && surveyedCoasts++ < 12) {
                var terrain = sampleHeightGrid(source, site, MarketTownHeightGrid.OLD_LANDSCAPE_EXTENT, true, false, false, true);
                if (terrain.harbor() != null) return site;
            }
            if (fallback != null && !candidate.coastal() && checked >= 60) break;
        }
        return fallback;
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

    private record LandscapeCandidate(int x, int z, double distance, double score, boolean coastal) {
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
