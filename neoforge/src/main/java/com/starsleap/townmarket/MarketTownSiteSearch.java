package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.function.IntBinaryOperator;

/** Surveys dry ground before any port appraisal. Only deterministic height probes; never loads a chunk. */
final class MarketTownSiteSearch {
    static final int MIN_CLEARANCE = 4_000;
    // Vanilla picks a spawn in an 11-by-11 chunk square around the generator origin after Level.Load.
    static final int SPAWN_MARGIN = 128;
    static final int NORMAL_RADIUS = 6_800;
    static final int FALLBACK_RADIUS = 9_200;
    static final int LAST_RESORT_RADIUS = 13_800;
    private static final int STEP = 224;
    private static final int[] SHIFTS = {0, -48, 48, -96, 96};
    private static final int[] DISTRICT_X = {-192, -96, 0, 96, 192};
    private static final int[] DISTRICT_Z = {-240, -160, -80, 0, 80, 160, 240};

    @FunctionalInterface
    interface BiomeMatch { boolean at(int x, int z); }

    private final IntBinaryOperator surface;
    private final BiomeMatch plains, ocean;
    private final int spawnX, spawnZ, sea, ceiling;
    private final HashMap<Long, Integer> heights = new HashMap<>();
    private final HashSet<Long> checked = new HashSet<>();

    MarketTownSiteSearch(IntBinaryOperator surface, BiomeMatch plains, BiomeMatch ocean, int spawnX, int spawnZ, int sea, int ceiling) {
        this.surface = surface;
        this.plains = plains;
        this.ocean = ocean;
        this.spawnX = spawnX;
        this.spawnZ = spawnZ;
        this.sea = sea;
        this.ceiling = ceiling;
    }

    MarketOutpostStructure.LandscapeSite select(long seed) {
        var random = RandomSource.create(seed ^ 0x91070A1L);
        int phaseX = random.nextInt(STEP), phaseZ = random.nextInt(STEP);
        var inner = survey(phaseX, phaseZ, 0, NORMAL_RADIUS);
        var nearby = refine(inner, NORMAL_RADIUS, 85);
        if (nearby != null && nearby.land() >= 15) return nearby.site();
        var outer = survey(phaseX, phaseZ, NORMAL_RADIUS, FALLBACK_RADIUS);
        outer.addAll(inner.subList(Math.min(85, inner.size()), inner.size()));
        outer.sort(Comparator.comparingDouble(Lead::score).reversed());
        var distant = refine(outer, FALLBACK_RADIUS, 180);
        if (distant != null && (nearby == null || nearby.score() < distant.score())) return distant.site();
        if (nearby != null) return nearby.site();
        // Only worlds with no accepted local site pay for a separate outer survey.
        // Keep the full footprint, spawn buffer and the same dry-ground/gate checks.
        var remote = refine(survey(phaseX, phaseZ, FALLBACK_RADIUS, LAST_RESORT_RADIUS), LAST_RESORT_RADIUS, 240);
        return remote == null ? null : remote.site();
    }

    private ArrayList<Lead> survey(int phaseX, int phaseZ, int from, int radius) {
        var leads = new ArrayList<Lead>();
        for (int dx = phaseX - (radius / STEP + 1) * STEP; dx <= radius; dx += STEP) {
            for (int dz = phaseZ - (radius / STEP + 1) * STEP; dz <= radius; dz += STEP) {
                double distance = Math.hypot(dx, dz);
                int x = spawnX + dx, z = spawnZ + dz;
                if (distance <= from || distance > radius + STEP / 2 || !clearOfSpawn(x, z, -STEP / 2)) continue;
                int[] nearby = {height(x, z), height(x - 84, z), height(x + 84, z), height(x, z - 96), height(x, z + 96)};
                Arrays.sort(nearby);
                // Don't let the precise center of the mesh cell reject a neighboring valley/terrace.
                if (nearby[2] < sea || nearby[2] > ceiling + 12) continue;
                double score = 5.0 * (nearby[0] >= sea ? 2 : nearby[1] >= sea ? 1 : 0)
                        - (nearby[3] - nearby[1]) * 0.72 - (nearby[4] - nearby[0]) * 0.23
                        - Math.max(0, nearby[2] - sea - 38) * 0.14
                        - distance * 0.004 - Math.max(0, distance - NORMAL_RADIUS) * 0.008;
                if (plains.at(x, z)) score += 6;
                leads.add(new Lead(x, z, score));
            }
        }
        leads.sort(Comparator.comparingDouble(Lead::score).reversed());
        return leads;
    }

    private SurveyedSite refine(List<Lead> leads, int radius, int budget) {
        MarketOutpostStructure.LandscapeSite best = null;
        double bestScore = Double.NEGATIVE_INFINITY, bestLand = 0;
        int surveyed = 0, firstSuccess = Integer.MAX_VALUE;
        for (Lead lead : leads) {
            if (++surveyed > budget || surveyed > (long) firstSuccess + 7) break;
            // Start near the coarse lead and then examine the rest of each 224-block cell.
            for (int ring = 0; ring <= 2; ring++) {
                for (int ix = 0; ix < SHIFTS.length; ix++) for (int iz = 0; iz < SHIFTS.length; iz++) {
                    if ((Math.max(ix, iz) + 1) / 2 != ring) continue;
                    int x = lead.x() + SHIFTS[ix], z = lead.z() + SHIFTS[iz];
                    double distance = Math.hypot((long) x - spawnX, (long) z - spawnZ);
                    if (distance > radius || !clearOfSpawn(x, z, 0) || !checked.add(ChunkPos.pack(x, z))) continue;
                    Grade grade = gradeAt(x, z);
                    if (grade == null) continue;
                    double score = grade.usablePercent() * 0.7 - grade.relief() * 0.8 - grade.earthwork()
                            + (plains.at(x, z) ? 4 : 0) - distance * 0.005;
                    // Prefer a possible shore only among good dry sites; berth approval is a later, stricter survey.
                    if (score + 88 <= bestScore) continue;
                    score += coastPreference(x, z);
                    var site = new BlockPos(x, grade.y(), z);
                    int normal = MarketOutpostStructure.adaptiveExtent(grade.usablePercent(), grade.relief(), 0);
                    if (!suitableApproaches(x, z, grade.y(), normal)) continue;
                    int extent = MarketOutpostStructure.surveyAdaptiveExtent(this::height, site, sea,
                            grade.usablePercent(), grade.relief());
                    double land = settlementLand(x, z, normal);
                    if (extent != normal) {
                        double expandedLand = settlementLand(x, z, extent);
                        if (expandedLand + 2 < land || !suitableApproaches(x, z, grade.y(), extent)) extent = normal;
                        else land = expandedLand;
                    }
                    score += 3 * land;
                    if (score <= bestScore) continue;
                    bestScore = score;
                    best = new MarketOutpostStructure.LandscapeSite(site, extent);
                    bestLand = land;
                    if (land >= 15) firstSuccess = Math.min(firstSuccess, surveyed);
                }
            }
        }
        return best == null ? null : new SurveyedSite(best, bestScore, bestLand);
    }

    private Grade gradeAt(int x, int z) {
        int y = height(x, z);
        if (y < sea || y > ceiling) return null;
        int min = y, max = y;
        for (int dx : new int[]{-64, 0, 64}) for (int dz : new int[]{-22, 28, 76}) {
            int raw = height(x + dx, z + dz);
            if (raw < sea || raw > ceiling) return null;
            min = Math.min(min, raw);
            max = Math.max(max, raw);
            if (max - min > TownLandform.MAX_CUT + TownLandform.MAX_FILL) return null;
        }
        // Compare usable ground across the built neighborhoods, not the entire administrative square.
        int usable = 0;
        int[] district = new int[DISTRICT_X.length * DISTRICT_Z.length];
        int i = 0;
        for (int dx : DISTRICT_X) for (int dz : DISTRICT_Z) {
            int row = height(x + dx, z + dz);
            district[i++] = row;
            if (row >= sea && row <= ceiling + 16 && Math.abs(row - y) <= 46) usable++;
        }
        if (usable < 24) return null;
        Arrays.sort(district);
        int relief = district[31] - district[3];
        if (relief > 65) return null;
        var bench = TownLandform.civicBench(this::height, x, z, sea, ceiling);
        return bench == null ? null : new Grade(bench.floor(), usable * 100 / district.length, relief, bench.earthwork());
    }

    private boolean suitableApproaches(int x, int z, int centerY, int extent) {
        for (int sign : new int[]{-1, 1}) {
            int gateDistance = Math.abs(TownMarketTownBuilder.surveyedGate(x, z, extent, sign < 0));
            for (int offset : new int[]{-8, 0, 8}) {
                int gate = height(x + offset, z + sign * gateDistance);
                if (gate < sea || gate > ceiling + 16 || Math.abs(gate - centerY) > 54) return false;
            }
            // Propagate an interval of feasible pavement heights along the two travel corridors.
            // 32 blocks give 16 blocks of climb; the local bench may cut or fill at most 13 here.
            int low = centerY, high = centerY, wetRun = 0;
            for (int d = 32; d <= gateDistance + 48; d += 32) {
                int row = height(x, z + sign * d);
                wetRun = row < sea ? wetRun + 1 : 0;
                if (wetRun > 1 || row > ceiling + 16) return false;
                if (row < sea) {
                    low = Math.max(low - 16, sea);
                    high += 16;
                } else {
                    low = Math.max(low - 16, row - 13);
                    high = Math.min(high + 16, row + 13);
                }
                if (low > high) return false;
            }
        }
        return true;
    }

    private double settlementLand(int x, int z, int extent) {
        double worst = 20;
        for (int sign : new int[]{-1, 1}) {
            int gate = Math.abs(TownMarketTownBuilder.surveyedGate(x, z, extent, sign < 0));
            int villagePlots = 0, goodRows = 0;
            for (int forward = 30; forward <= 260; forward += 32) {
                int row = z + sign * (gate + forward);
                int road = height(x, row), plots = 0;
                if (road < sea) continue;
                for (int dx = -144; dx <= 144; dx += 24) {
                    if (Math.abs(dx) < 22) continue;
                    int y = height(x + dx, row);
                    if (y < sea || y > ceiling || Math.abs(road - y) > 13) continue;
                    boolean dry = true;
                    for (int cross : new int[]{-9, 9}) for (int along : new int[]{-9, 9}) {
                        int corner = height(x + dx + cross, row + along);
                        if (corner < sea || Math.abs(corner - y) > 7) dry = false;
                    }
                    if (dry) plots++;
                }
                villagePlots += plots;
                if (plots >= 3) goodRows++;
            }
            // Reward the weaker village, not the average: a large southern village must not hide an empty north.
            worst = Math.min(worst, Math.min(12, villagePlots * 0.4) + Math.min(8, goodRows * 2));
        }
        double innerLand = 0;
        for (int east : new int[]{-1, 1}) for (int south : new int[]{-1, 1}) {
            int dry = 0;
            for (int dx : new int[]{100, 160, 220}) for (int dz : new int[]{80, 150, 220}) {
                if (height(x + east * dx, z + south * dz) >= sea) dry++;
            }
            innerLand += Math.min(4, dry) * 0.25;
        }
        return worst + innerLand;
    }

    private int coastPreference(int x, int z) {
        int result = 0;
        for (int sign : new int[]{-1, 1}) for (boolean alongX : new boolean[]{true, false}) {
            int wet = 0, seas = 0;
            for (int side : new int[]{-48, 0, 48}) {
                int wx = x + (alongX ? sign * 270 : side);
                int wz = z + (alongX ? side : sign * 270);
                if (height(wx, wz) == sea - 1) {
                    wet++;
                    if (ocean.at(wx, wz)) seas++;
                }
            }
            if (wet >= 2) result = Math.max(result, seas >= 2 ? 16 : 7);
        }
        return result;
    }

    private boolean clearOfSpawn(int x, int z, int margin) {
        return TownTerritory.distanceTo(x, z, MarketTownHeightGrid.MAX_ADAPTIVE_EXTENT, spawnX, spawnZ)
                >= MIN_CLEARANCE + SPAWN_MARGIN + margin;
    }

    private int height(int x, int z) {
        return heights.computeIfAbsent(ChunkPos.pack(x, z), key -> surface.applyAsInt(x, z));
    }

    private record SurveyedSite(MarketOutpostStructure.LandscapeSite site, double score, double land) {}
    private record Lead(int x, int z, double score) {}
    private record Grade(int y, int usablePercent, int relief, double earthwork) {}
}
