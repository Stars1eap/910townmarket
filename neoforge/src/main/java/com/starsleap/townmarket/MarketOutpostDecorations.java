package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelData;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.Consumer;

/**
 * Structure generation runs on chunk worker threads. Entity spawning, block
 * entity updates and neighbour chunk access must be deferred until those chunks
 * are fully available on the server thread.
 */
final class MarketOutpostDecorations {
    private static final Map<OutpostKey, PendingOutpost> PENDING = new ConcurrentHashMap<>();
    private static final Map<OutpostKey, MaterializationJob> MATERIALIZING =
            new ConcurrentHashMap<>();
    private static final int MAX_DECORATIONS_PER_TICK = 2;
    private static final int LOAD_RADIUS = 18;
    private static final int WRITES_PER_TICK = 6000;
    private static final int TEMPLATES_PER_TICK = 2;
    private static final int TOWN_EXTENT = 272;
    private static final int NORTH_APPROACH_OFFSET = -276;
    private static final int COMPLETION_MARKER_Y = -56;
    private static MinecraftServer currentServer;
    private static ExecutorService buildExecutor;

    private MarketOutpostDecorations() {
    }

    static void reset() {
        MATERIALIZING.clear();
        PENDING.clear();
        if (buildExecutor != null) {
            buildExecutor.shutdownNow();
            buildExecutor = null;
        }
        currentServer = null;
    }

    static void enqueueGeneration(ServerLevel level, BlockPos origin) {
        enqueue(level, origin, true);
    }

    static void enqueueRepair(ServerLevel level, BlockPos origin) {
        enqueue(level, origin, false);
    }

    static BlockPos findPendingBuildNear(
            ServerLevel level,
            BlockPos near,
            double maxDistanceSqr
    ) {
        BlockPos best = null;
        double bestDistance = maxDistanceSqr;
        for (PendingOutpost pending : PENDING.values()) {
            if (!pending.build
                    || pending.loadFailed
                    || !pending.key().dimension().equals(level.dimension())) {
                continue;
            }
            double dx = pending.origin().getX() + 0.5 - near.getX();
            double dz = pending.origin().getZ() + 0.5 - near.getZ();
            double distance = dx * dx + dz * dz;
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = pending.origin();
            }
        }
        return best;
    }

    static void whenMaterialized(
            ServerLevel level,
            BlockPos origin,
            Consumer<BlockPos> callback
    ) {
        OutpostKey key = new OutpostKey(level.dimension(), origin.immutable());
        PendingOutpost pending = PENDING.get(key);
        if (pending == null || !pending.build) {
            callback.accept(origin.immutable());
            return;
        }
        pending.waiters.add(callback);
    }

    private static void enqueue(ServerLevel level, BlockPos origin, boolean build) {
        BlockPos immutable = origin.immutable();
        OutpostKey key = new OutpostKey(level.dimension(), immutable);
        PendingOutpost requested = new PendingOutpost(key, immutable, build);
        boolean[] changed = {false};
        PENDING.compute(key, (ignored, existing) -> {
            if (existing == null) {
                changed[0] = true;
                return requested;
            }
            if (build && !existing.build) {
                requested.waiters.addAll(existing.waiters);
                changed[0] = true;
                return requested;
            }
            return existing;
        });
        if (changed[0]) {
            TownMarketMod.LOGGER.info(
                    "Queued 910 outpost {} after chunk generation at {}",
                    build ? "materialization" : "repair",
                    immutable
            );
        }
    }

    static BlockPos northApproach(BlockPos origin) {
        return origin.offset(0, 0, NORTH_APPROACH_OFFSET);
    }

    static BlockPos townArrival(BlockPos origin) {
        return origin.offset(0, 0, TownMarketTownBuilder.northGateZ() + 18);
    }

    static void setTownSpawn(ServerLevel level, BlockPos origin) {
        BlockPos raw = northApproach(origin);
        boolean chunkLoaded = level.getChunkSource().getChunkNow(
                raw.getX() >> 4,
                raw.getZ() >> 4
        ) != null;
        int spawnY = chunkLoaded
                ? level.getHeight(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        raw.getX(),
                        raw.getZ()
                )
                : level.getChunkSource().getGenerator().getFirstFreeHeight(
                        raw.getX(),
                        raw.getZ(),
                        Heightmap.Types.WORLD_SURFACE_WG,
                        level,
                        level.getChunkSource().randomState()
                );
        BlockPos approach = new BlockPos(
                raw.getX(),
                spawnY,
                raw.getZ()
        );
        LevelData.RespawnData data = LevelData.RespawnData.of(
                level.dimension(),
                approach,
                0.0F,
                0.0F
        );
        level.setRespawnData(data);
        if (level.getLevelData()
                instanceof net.minecraft.world.level.storage.WritableLevelData writable) {
            writable.setSpawn(data);
        }
        TownMarketMod.LOGGER.info(
                "Using the north approach outside the 910 city as the world spawn: {}",
                approach
        );
    }

    static void tick(MinecraftServer server) {
        if (currentServer != server) {
            if (currentServer != null) {
                PENDING.clear();
                MATERIALIZING.clear();
            }
            currentServer = server;
        }
        processMaterializationJobs(server);
        int processed = 0;
        for (ServerLevel level : server.getAllLevels()) {
            for (PendingOutpost pending : PENDING.values()) {
                if (processed >= MAX_DECORATIONS_PER_TICK) {
                    return;
                }
                if (!pending.key().dimension().equals(level.dimension())) {
                    continue;
                }
                if (!pending.build && isCenterChunkLoaded(level, pending.origin())) {
                    if (!isMaterialized(level, pending.origin())) {
                        PENDING.remove(pending.key(), pending);
                        TownMarketMod.LOGGER.warn(
                                "Ignoring incomplete 910 structure at {}; it will be generated with its structure chunks",
                                pending.origin()
                        );
                        continue;
                    }
                    TownNpcLoader.register(level, pending.origin());
                    VillageMarketStall.rememberPlacement(level, pending.origin());
                }
                if (pending.build) {
                    if (pending.loading
                            || pending.loadFailed
                            || MATERIALIZING.containsKey(pending.key())) {
                        continue;
                    }
                    pending.loading = true;
                    startBuildLoad(level, pending);
                    processed++;
                    continue;
                }
                if (!isDecorationAreaLoaded(level, pending.origin())) {
                    continue;
                }
                PENDING.remove(pending.key(), pending);
                try {
                    repair(level, pending.origin());
                    TownMarketMod.LOGGER.info(
                            "Decorated generated 910 outpost at {}",
                            pending.origin()
                    );
                } catch (RuntimeException exception) {
                    TownMarketMod.LOGGER.error(
                            "Failed to decorate generated 910 outpost at {}",
                            pending.origin(),
                            exception
                    );
                }
                processed++;
            }
        }
    }

    private static void startBuildLoad(ServerLevel level, PendingOutpost pending) {
        ChunkPos chunk = new ChunkPos(
                pending.origin().getX() >> 4,
                pending.origin().getZ() >> 4
        );
        java.util.concurrent.CompletableFuture<?> load;
        try {
            load = level.getChunkSource().addTicketAndLoadWithRadius(
                    TicketType.PLAYER_LOADING,
                    chunk,
                    LOAD_RADIUS
            );
        } catch (RuntimeException exception) {
            pending.loadFailed = true;
            pending.loading = false;
            TownMarketMod.LOGGER.error(
                    "Failed to start the full 910 outpost area load at {}",
                    pending.origin(),
                    exception
            );
            completePending(pending, null);
            return;
        }
        load.whenComplete((ignored, error) -> level.getServer().execute(() -> {
            pending.loading = false;
            if (error != null) {
                pending.loadFailed = true;
                releaseLoadTicket(level, chunk);
                TownMarketMod.LOGGER.error(
                        "Failed to load the 500-block 910 city area at {}",
                        pending.origin(),
                        error
                );
                completePending(pending, null);
                return;
            }
            try {
                startMaterialization(level, pending, chunk);
            } catch (RuntimeException exception) {
                pending.loadFailed = true;
                releaseLoadTicket(level, chunk);
                TownMarketMod.LOGGER.error(
                        "Failed to schedule the 500-block 910 city build at {}",
                        pending.origin(),
                        exception
                );
                completePending(pending, null);
            }
        }));
    }

    private static void startMaterialization(
            ServerLevel level,
            PendingOutpost pending,
            ChunkPos loadChunk
    ) {
        if (MATERIALIZING.containsKey(pending.key())) {
            return;
        }
        ExecutorService executor = buildExecutor();
        LinkedBlockingQueue<BuildWrite> writes =
                new LinkedBlockingQueue<>(8192);
        BoundingBox cityBounds = new BoundingBox(
                pending.origin().getX() - TOWN_EXTENT,
                pending.origin().getY() - 64,
                pending.origin().getZ() - TOWN_EXTENT,
                pending.origin().getX() + TOWN_EXTENT,
                pending.origin().getY() + 128,
                pending.origin().getZ() + TOWN_EXTENT
        );
        List<Identifier> templateIds = TownMarketTownBuilder.templateIds();
        StructureTemplateManager templateManager =
                level.getStructureTemplateManager();
        Map<Identifier, Vec3i> templateSizes = new HashMap<>();
        for (Identifier id : templateIds) {
            templateManager.get(id).ifPresent(
                    template -> templateSizes.put(id, template.getSize())
            );
        }
        if (templateSizes.isEmpty()) {
            throw new IllegalStateException(
                    "No 910 structure templates could be loaded before city materialization"
            );
        }
        if (templateSizes.size() != templateIds.size()) {
            TownMarketMod.LOGGER.warn(
                    "Loaded {} / {} 910 structure templates before materialization",
                    templateSizes.size(),
                    templateIds.size()
            );
        } else {
            TownMarketMod.LOGGER.info(
                    "Loaded all {} 910 structure templates before materialization",
                    templateSizes.size()
            );
        }
        HeightLookup heights = sampleHeightLookup(level, pending.origin());
        MaterializationJob job = new MaterializationJob(
                level,
                pending,
                loadChunk,
                writes,
                cityBounds,
                level.getSeed(),
                templateManager,
                templateSizes,
                heights
        );
        MATERIALIZING.put(pending.key(), job);
        try {
            executor.execute(() -> buildPlan(job));
        } catch (RuntimeException exception) {
            MATERIALIZING.remove(pending.key(), job);
            throw exception;
        }
        TownMarketMod.LOGGER.info(
                "Queued chunked materialization for the 500-block 910 city at {}",
                pending.origin()
        );
    }

    private static ExecutorService buildExecutor() {
        if (buildExecutor == null) {
            buildExecutor = Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "910-town-plan-builder");
                thread.setDaemon(true);
                return thread;
            });
        }
        return buildExecutor;
    }

    private static void buildPlan(MaterializationJob job) {
        try {
            DeferredTemplatePlacer templates = new DeferredTemplatePlacer(
                    job.templateSizes,
                    job.templates
            );
            TownMarketTownBuilder.build(
                    job.origin(),
                    RandomSource.create(
                            job.origin().asLong() ^ job.seed
                    ),
                    (pos, state) -> {
                        try {
                            job.writes.put(new BuildWrite(pos.immutable(), state));
                        } catch (InterruptedException exception) {
                            Thread.currentThread().interrupt();
                            throw new RuntimeException(
                                    "Interrupted while planning 910 city block writes",
                                    exception
                            );
                        }
                    },
                    job.cityBounds,
                    job.heights::surfaceY,
                    templates
            );
        } catch (Throwable throwable) {
            job.failure = throwable;
        } finally {
            job.planningDone = true;
        }
    }

    private static void processMaterializationJobs(MinecraftServer server) {
        for (MaterializationJob job : List.copyOf(MATERIALIZING.values())) {
            if (!job.level.getServer().equals(server)) {
                continue;
            }
            job.tick(server);
        }
    }

    private static void finishMaterialization(MaterializationJob job) {
        try {
            TownMarketTownBuilder.decorateBanners(job.level, job.origin());
            TownMarketTownBuilder.populateChests(job.level, job.origin());
            VillageMarketStall.rememberPlacement(job.level, job.origin());
            job.level.setBlock(
                    completionMarker(job.origin()),
                    Blocks.BEDROCK.defaultBlockState(),
                    3
            );
            setTownSpawn(job.level, job.origin());
            TownNpcLoader.register(job.level, job.origin());
            TownMarketMod.LOGGER.info(
                    "Materialized natural 500-block 910 city at {} in {} server ticks",
                    job.origin(),
                    job.elapsedTicks
            );
            completePending(job.pending, job.origin());
        } catch (RuntimeException exception) {
            failMaterialization(job, exception);
        } finally {
            MATERIALIZING.remove(job.pending.key(), job);
            releaseLoadTicket(job.level, job.loadChunk);
        }
    }

    private static void failMaterialization(
            MaterializationJob job,
            Throwable throwable
    ) {
        TownMarketMod.LOGGER.error(
                "Failed to materialize the 500-block 910 city at {}",
                job.origin(),
                throwable
        );
        completePending(job.pending, null);
    }

    private static void releaseLoadTicket(ServerLevel level, ChunkPos chunk) {
        try {
            level.getChunkSource().removeTicketWithRadius(
                    TicketType.PLAYER_LOADING,
                    chunk,
                    LOAD_RADIUS
            );
        } catch (RuntimeException exception) {
            TownMarketMod.LOGGER.warn(
                    "Failed to release 910 city chunk ticket at {}",
                    chunk,
                    exception
            );
        }
    }

    private static BlockPos completionMarker(BlockPos origin) {
        return origin.offset(0, COMPLETION_MARKER_Y, 0);
    }

    private static void completePending(
            PendingOutpost pending,
            BlockPos origin
    ) {
        PENDING.remove(pending.key(), pending);
        for (Consumer<BlockPos> waiter : List.copyOf(pending.waiters)) {
            try {
                waiter.accept(origin);
            } catch (RuntimeException exception) {
                TownMarketMod.LOGGER.error(
                        "910 pending-town completion callback failed",
                        exception
                );
            }
        }
        pending.waiters.clear();
    }

    static boolean isMaterialized(ServerLevel level, BlockPos origin) {
        return level.getBlockState(completionMarker(origin))
                .is(Blocks.BEDROCK);
    }

    private static boolean isCenterChunkLoaded(ServerLevel level, BlockPos origin) {
        return level.getChunkSource().getChunkNow(origin.getX() >> 4, origin.getZ() >> 4) != null;
    }

    private static boolean isDecorationAreaLoaded(ServerLevel level, BlockPos origin) {
        int[][] corners = {
                {-TOWN_EXTENT, -TOWN_EXTENT},
                {TOWN_EXTENT, -TOWN_EXTENT},
                {-TOWN_EXTENT, TOWN_EXTENT},
                {TOWN_EXTENT, TOWN_EXTENT}
        };
        for (int[] corner : corners) {
            int chunkX = (origin.getX() + corner[0]) >> 4;
            int chunkZ = (origin.getZ() + corner[1]) >> 4;
            LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
            if (chunk == null) {
                return false;
            }
        }
        return true;
    }

    static void repair(ServerLevel level, BlockPos origin) {
        TownMarketTownBuilder.decorateBanners(level, origin);
        TownMarketTownBuilder.populateChests(level, origin);
        VillageMarketStall.rememberPlacement(level, origin);
        TownNpcLoader.register(level, origin);
    }

    private static HeightLookup sampleHeightLookup(
            ServerLevel level,
            BlockPos origin
    ) {
        final int step = 4;
        final int span = TOWN_EXTENT * 2;
        final int grid = span / step + 1;
        int[] values = new int[grid * grid];
        int minX = origin.getX() - TOWN_EXTENT;
        int minZ = origin.getZ() - TOWN_EXTENT;
        for (int z = 0; z < grid; z++) {
            for (int x = 0; x < grid; x++) {
                values[z * grid + x] = level.getHeight(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        minX + x * step,
                        minZ + z * step
                );
            }
        }
        return new HeightLookup(origin, step, grid, values);
    }

    private record HeightLookup(
            BlockPos origin,
            int step,
            int grid,
            int[] values
    ) {
        private int surfaceY(int worldX, int worldZ) {
            double localX = (worldX - (origin.getX() - TOWN_EXTENT))
                    / (double) step;
            double localZ = (worldZ - (origin.getZ() - TOWN_EXTENT))
                    / (double) step;
            int x0 = Math.max(0, Math.min(grid - 1, (int) Math.floor(localX)));
            int z0 = Math.max(0, Math.min(grid - 1, (int) Math.floor(localZ)));
            int x1 = Math.min(grid - 1, x0 + 1);
            int z1 = Math.min(grid - 1, z0 + 1);
            double tx = Math.max(0.0, Math.min(1.0, localX - x0));
            double tz = Math.max(0.0, Math.min(1.0, localZ - z0));
            double top = values[z0 * grid + x0] * (1.0 - tx)
                    + values[z0 * grid + x1] * tx;
            double bottom = values[z1 * grid + x0] * (1.0 - tx)
                    + values[z1 * grid + x1] * tx;
            return (int) Math.round(top * (1.0 - tz) + bottom * tz);
        }
    }

    private static final class MaterializationJob {
        private final ServerLevel level;
        private final PendingOutpost pending;
        private final ChunkPos loadChunk;
        private final LinkedBlockingQueue<BuildWrite> writes;
        private final BoundingBox cityBounds;
        private final List<TemplateRequest> templates = new CopyOnWriteArrayList<>();
        private final long seed;
        private final StructureTemplateManager templateManager;
        private final Map<Identifier, Vec3i> templateSizes;
        private final HeightLookup heights;
        private volatile Throwable failure;
        private volatile boolean planningDone;
        private boolean templateStage;
        private boolean finishing;
        private int elapsedTicks;
        private Deque<TemplateRequest> pendingTemplates = new ArrayDeque<>();
        private TownMarketTownBuilder.TemplatePlacer actualTemplatePlacer;

        private MaterializationJob(
                ServerLevel level,
                PendingOutpost pending,
                ChunkPos loadChunk,
                LinkedBlockingQueue<BuildWrite> writes,
                BoundingBox cityBounds,
                long seed,
                StructureTemplateManager templateManager,
                Map<Identifier, Vec3i> templateSizes,
                HeightLookup heights
        ) {
            this.level = level;
            this.pending = pending;
            this.loadChunk = loadChunk;
            this.writes = writes;
            this.cityBounds = cityBounds;
            this.seed = seed;
            this.templateManager = templateManager;
            this.templateSizes = Map.copyOf(templateSizes);
            this.heights = heights;
        }

        private BlockPos origin() {
            return pending.origin();
        }

        private void tick(MinecraftServer server) {
            if (finishing) {
                return;
            }
            elapsedTicks++;
            if (failure != null) {
                finishing = true;
                failMaterialization(this, failure);
                MATERIALIZING.remove(pending.key(), this);
                releaseLoadTicket(level, loadChunk);
                return;
            }

            int remaining = WRITES_PER_TICK;
            BuildWrite write;
            while (remaining-- > 0 && (write = writes.poll()) != null) {
                if (!level.getBlockState(write.pos()).equals(write.state())) {
                    level.setBlock(write.pos(), write.state(), 2);
                }
            }

            if (planningDone && writes.isEmpty() && !templateStage) {
                if (templates.isEmpty()) {
                    failure = new IllegalStateException(
                            "910 town planner produced no template requests"
                    );
                    return;
                }
                templateStage = true;
                pendingTemplates = new ArrayDeque<>(templates);
                actualTemplatePlacer = TownMarketTownBuilder.templatePlacer(level);
            }

            if (templateStage) {
                int templateBudget = TEMPLATES_PER_TICK;
                while (templateBudget-- > 0 && !pendingTemplates.isEmpty()) {
                    TemplateRequest request = pendingTemplates.removeFirst();
                    boolean placed = actualTemplatePlacer.place(
                            request.id(),
                            request.origin(),
                            request.rotation(),
                            cityBounds,
                            request.random()
                    );
                    if (!placed) {
                        TownMarketMod.LOGGER.error(
                                "910 city template {} could not be placed at {}",
                                request.id(),
                                request.origin()
                        );
                    }
                }
            }

            if (planningDone
                    && writes.isEmpty()
                    && templateStage
                    && pendingTemplates.isEmpty()) {
                finishing = true;
                finishMaterialization(this);
            }
        }
    }

    private static final class DeferredTemplatePlacer
            implements TownMarketTownBuilder.TemplatePlacer {
        private final Map<Identifier, Vec3i> sizes;
        private final List<TemplateRequest> requests;

        private DeferredTemplatePlacer(
                Map<Identifier, Vec3i> sizes,
                List<TemplateRequest> requests
        ) {
            this.sizes = sizes;
            this.requests = requests;
        }

        @Override
        public Vec3i size(Identifier id) {
            return sizes.get(id);
        }

        @Override
        public boolean place(
                Identifier id,
                BlockPos origin,
                Rotation rotation,
                BoundingBox chunkBounds,
                RandomSource random
        ) {
            requests.add(new TemplateRequest(
                    id,
                    origin.immutable(),
                    rotation,
                    random
            ));
            return true;
        }
    }

    private record BuildWrite(BlockPos pos, BlockState state) {
    }

    private record TemplateRequest(
            Identifier id,
            BlockPos origin,
            Rotation rotation,
            RandomSource random
    ) {
    }

    private record OutpostKey(ResourceKey<Level> dimension, BlockPos origin) {
    }

    private static final class PendingOutpost {
        private final OutpostKey key;
        private final BlockPos origin;
        private final boolean build;
        private boolean loading;
        private boolean loadFailed;
        private final List<Consumer<BlockPos>> waiters =
                new CopyOnWriteArrayList<>();

        private PendingOutpost(OutpostKey key, BlockPos origin, boolean build) {
            this.key = key;
            this.origin = origin;
            this.build = build;
        }

        private OutpostKey key() {
            return key;
        }

        private BlockPos origin() {
            return origin;
        }
    }
}
