package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;

import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.concurrent.ConcurrentHashMap;

final class TownNpcLoader {
    private static final double ACTIVATION_DISTANCE = 160.0;
    private static final double ACTIVATION_DISTANCE_SQR =
            ACTIVATION_DISTANCE * ACTIVATION_DISTANCE;
    private static final Map<String, TownCenter> CENTERS = new ConcurrentHashMap<>();
    private static int tickCounter;

    private TownNpcLoader() {
    }

    static void reset() {
        CENTERS.clear();
        tickCounter = 0;
    }

    static void register(ServerLevel level, BlockPos origin) {
        BlockPos immutable = origin.immutable();
        String key = level.dimension().identifier() + "|" + immutable.asLong();
        CENTERS.computeIfAbsent(
                key,
                ignored -> new TownCenter(level, immutable, MarketOutpostWorldgen.compactTerrain(level))
        );
    }

    static int activateForVisitor(
            ServerLevel level,
            BlockPos origin,
            BlockPos focus,
            int targetCount
    ) {
        register(level, origin);
        TownCenter center = CENTERS.get(
                level.dimension().identifier() + "|" + origin.asLong()
        );
        if (center == null) {
            return 0;
        }
        double maxDistance = 160.0 * 160.0;
        List<TownMarketTownBuilder.PopulationTask> guards = new ArrayList<>();
        List<TownMarketTownBuilder.PopulationTask> residents = new ArrayList<>();
        for (TownMarketTownBuilder.PopulationTask task : center.tasks) {
            double dx = task.pos().getX() + 0.5 - focus.getX();
            double dz = task.pos().getZ() + 0.5 - focus.getZ();
            if (dx * dx + dz * dz > maxDistance) {
                continue;
            }
            if (task.kind() == TownMarketTownBuilder.PopulationKind.GUARD) {
                guards.add(task);
            } else {
                residents.add(task);
            }
        }
        Comparator<TownMarketTownBuilder.PopulationTask> byDistance =
                Comparator.comparingDouble(task -> {
                    double dx = task.pos().getX() + 0.5 - focus.getX();
                    double dz = task.pos().getZ() + 0.5 - focus.getZ();
                    return dx * dx + dz * dz;
                });
        guards.sort(byDistance);
        residents.sort(byDistance);
        int guardCursor = 0;
        int residentCursor = 0;
        int spawned = 0;
        for (int index = 0; spawned < targetCount; index++) {
            TownMarketTownBuilder.PopulationTask task;
            if (index % 3 == 0 && guardCursor < guards.size()) {
                task = guards.get(guardCursor++);
            } else if (residentCursor < residents.size()) {
                task = residents.get(residentCursor++);
            } else if (guardCursor < guards.size()) {
                task = guards.get(guardCursor++);
            } else {
                break;
            }
            if (!taskChunkLoaded(level, task.pos())) {
                continue;
            }
            if (TownMarketTownBuilder.populationTaskExists(level, task)) {
                continue;
            }
            BlockPos spawnPos = center.expanded ? TownMarketTownBuilder.findTownNpcSpawn(level, task)
                    : TownMarketTownBuilder.findSpawnNear(level, task.pos(),
                            task.kind() == TownMarketTownBuilder.PopulationKind.GUARD ? 2 : 6);
            if (spawnPos == null) {
                continue;
            }
            if (TownMarketTownBuilder.spawnPopulationTask(
                    level,
                    task.at(spawnPos)
            )) {
                spawned++;
            }
        }
        center.nextScanTick = 0L;
        TownMarketMod.LOGGER.info(
                "Activated {} NPCs around visitor landing near {}",
                spawned,
                focus
        );
        return spawned;
    }

    static void tick(MinecraftServer server) {
        tickCounter++;
        if (tickCounter % 5 != 0) {
            return;
        }
        if (tickCounter % 20 == 0) {
            for (TownCenter center : CENTERS.values()) {
                ServerLevel level = server.getLevel(center.dimension());
                if (level != null) {
                    updateActivity(level, center);
                }
            }
        }
        int budget = 5;
        for (TownCenter center : CENTERS.values()) {
            ServerLevel level = server.getLevel(center.dimension());
            if (level == null || level.players().isEmpty()
                    || server.getTickCount() < center.nextScanTick) {
                continue;
            }
            int spawned = spawnBatch(level, center, budget);
            if (spawned == 0) {
                center.nextScanTick = server.getTickCount() + 200L;
            }
            budget -= spawned;
            if (budget <= 0) {
                break;
            }
        }
    }

    private static int spawnBatch(
            ServerLevel level,
            TownCenter center,
            int budget
    ) {
        int remaining = budget;
        int attempts = center.tasks.size();
        while (remaining > 0 && attempts-- > 0) {
            TownMarketTownBuilder.PopulationTask task =
                    center.tasks.get(center.cursor);
            center.cursor = (center.cursor + 1) % center.tasks.size();
            double visibleDistance = ACTIVATION_DISTANCE_SQR;
            if (level.players().stream().noneMatch(player ->
                    player.distanceToSqr(
                            task.pos().getX() + 0.5,
                            task.pos().getY(),
                            task.pos().getZ() + 0.5
                    ) <= visibleDistance)) {
                continue;
            }
            if (!taskChunkLoaded(level, task.pos())) {
                continue;
            }
            if (TownMarketTownBuilder.populationTaskExists(level, task)) {
                continue;
            }
            BlockPos spawnPos = center.expanded ? TownMarketTownBuilder.findTownNpcSpawn(level, task)
                    : TownMarketTownBuilder.findSpawnNear(level, task.pos(),
                            task.kind() == TownMarketTownBuilder.PopulationKind.GUARD ? 2 : 6);
            if (spawnPos == null) {
                continue;
            }
            if (TownMarketTownBuilder.spawnPopulationTask(
                    level,
                    task.at(spawnPos)
            )) {
                remaining--;
            }
        }
        return budget - remaining;
    }

    private static void updateActivity(ServerLevel level, TownCenter center) {
        net.minecraft.world.phys.AABB area =
                new net.minecraft.world.phys.AABB(center.origin())
                        .inflate(center.extent, 144, center.extent);
        for (MarketGuard guard : level.getEntitiesOfClass(MarketGuard.class, area)) {
            guard.setNoAi(nearestPlayerDistanceSqr(level, guard) > 96.0 * 96.0);
        }
        for (TownResident resident : level.getEntitiesOfClass(TownResident.class, area)) {
            resident.setNoAi(nearestPlayerDistanceSqr(level, resident) > 96.0 * 96.0);
        }
    }

    private static double nearestPlayerDistanceSqr(
            ServerLevel level,
            net.minecraft.world.entity.Entity entity
    ) {
        double nearest = Double.POSITIVE_INFINITY;
        for (var player : level.players()) {
            nearest = Math.min(nearest, player.distanceToSqr(entity));
        }
        return nearest;
    }

    private static boolean taskChunkLoaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null
                && level.areEntitiesLoaded(ChunkPos.pack(pos));
    }

    private static final class TownCenter {
        private final ResourceKey<Level> dimension;
        private final BlockPos origin;
        private final List<TownMarketTownBuilder.PopulationTask> tasks;
        private final boolean expanded;
        private final int extent;
        private int cursor;
        private long nextScanTick;

        private TownCenter(ServerLevel level, BlockPos origin, MarketTownHeightGrid terrain) {
            this.dimension = level.dimension();
            this.origin = origin;
            this.expanded = terrain != null && terrain.expanded();
            this.extent = terrain == null ? MarketTownHeightGrid.LEGACY_EXTENT : terrain.extent();
            TownGenerationPlan plan = expanded
                    ? TownGenerationPlan.get(level.getStructureTemplateManager(), level.getSeed(), terrain) : null;
            this.tasks = TownMarketTownBuilder.populationTasks(origin, terrain,
                    plan == null ? Map.of() : plan.npcPosts(), plan == null ? Map.of() : plan.npcRoutes());
        }

        private ResourceKey<Level> dimension() {
            return dimension;
        }

        private BlockPos origin() {
            return origin;
        }
    }
}
