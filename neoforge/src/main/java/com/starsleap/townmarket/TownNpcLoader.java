package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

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
    private static MinecraftServer currentServer;

    private TownNpcLoader() {
    }

    static void reset() {
        CENTERS.clear();
        currentServer = null;
        tickCounter = 0;
    }

    static void register(ServerLevel level, BlockPos origin) {
        BlockPos immutable = origin.immutable();
        String key = level.dimension().identifier() + "|" + immutable.asLong();
        CENTERS.computeIfAbsent(
                key,
                ignored -> new TownCenter(level.dimension(), immutable)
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
        for (int index = 0; index < targetCount; index++) {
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
            BlockPos spawnPos = TownMarketTownBuilder.findSpawnNear(
                    level,
                    task.pos(),
                    task.kind() == TownMarketTownBuilder.PopulationKind.GUARD ? 2 : 6
            );
            if (spawnPos == null) {
                continue;
            }
            if (TownMarketTownBuilder.spawnPopulationTask(
                    level,
                    new TownMarketTownBuilder.PopulationTask(
                            task.kind(),
                            spawnPos,
                            task.name(),
                            task.variant(),
                            task.role(),
                            task.tag()
                    )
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
        if (currentServer != server) {
            currentServer = server;
            CENTERS.clear();
            loadSavedCenters(server);
        }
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
            if (level == null || level.players().stream().noneMatch(player ->
                    player.distanceToSqr(
                            center.origin().getX() + 0.5,
                            center.origin().getY(),
                            center.origin().getZ() + 0.5
                    ) <= ACTIVATION_DISTANCE_SQR)) {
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
        if (level.getServer().getTickCount() < center.nextScanTick) {
            return 0;
        }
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
            BlockPos spawnPos = TownMarketTownBuilder.findSpawnNear(
                    level,
                    task.pos(),
                    task.kind() == TownMarketTownBuilder.PopulationKind.GUARD ? 2 : 6
            );
            if (TownMarketTownBuilder.populationTaskExists(level, task)
                    || spawnPos == null) {
                continue;
            }
            if (TownMarketTownBuilder.spawnPopulationTask(
                    level,
                    new TownMarketTownBuilder.PopulationTask(
                            task.kind(),
                            spawnPos,
                            task.name(),
                            task.variant(),
                            task.role(),
                            task.tag()
                    )
            )) {
                remaining--;
            }
        }
        return budget - remaining;
    }

    private static void updateActivity(ServerLevel level, TownCenter center) {
        net.minecraft.world.phys.AABB area =
                new net.minecraft.world.phys.AABB(center.origin())
                        .inflate(ACTIVATION_DISTANCE);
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
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    private static void loadSavedCenters(MinecraftServer server) {
        for (String value : TownMarketMod.teamStore().marketStalls) {
            String[] parts = value.split("\\|");
            if (parts.length != 4) {
                continue;
            }
            Identifier dimensionId = Identifier.tryParse(parts[0]);
            if (dimensionId == null) {
                continue;
            }
            try {
                ResourceKey<Level> dimension = ResourceKey.create(
                        net.minecraft.core.registries.Registries.DIMENSION,
                        dimensionId
                );
                ServerLevel level = server.getLevel(dimension);
                if (level == null) {
                    continue;
                }
                BlockPos origin = new BlockPos(
                        Integer.parseInt(parts[1]),
                        Integer.parseInt(parts[2]),
                        Integer.parseInt(parts[3])
                );
                TownCenter center = new TownCenter(dimension, origin);
                CENTERS.put(key(center), center);
                MarketOutpostDecorations.enqueueRepair(level, origin);
            } catch (NumberFormatException ignored) {
            }
        }
    }

    private static String key(TownCenter center) {
        return center.dimension().identifier()
                + "|" + center.origin().asLong();
    }

    private static final class TownCenter {
        private final ResourceKey<Level> dimension;
        private final BlockPos origin;
        private final List<TownMarketTownBuilder.PopulationTask> tasks;
        private int cursor;
        private long nextScanTick;

        private TownCenter(ResourceKey<Level> dimension, BlockPos origin) {
            this.dimension = dimension;
            this.origin = origin;
            this.tasks = TownMarketTownBuilder.populationTasks(origin);
        }

        private ResourceKey<Level> dimension() {
            return dimension;
        }

        private BlockPos origin() {
            return origin;
        }
    }
}
