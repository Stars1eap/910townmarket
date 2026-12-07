package com.starsleap.townmarket;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.List;
import java.util.Optional;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMapper;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.Strategy;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Uses real resources and the production planner; no game or server is launched. */
public final class TownRepairGenerationTest {
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registerBlocks();
        checkEmblemTiles();
        Path directory = Files.createTempDirectory("910-repair-generation-");
        var location = new PackLocationInfo("town-repair-test", Component.literal("910 test"), PackSource.DEFAULT, Optional.empty());
        try (var storage = LevelStorageSource.createDefault(directory).createAccess("isolated");
             var resources = new MultiPackResourceManager(PackType.SERVER_DATA,
                     List.of(new PathPackResources(location, Path.of("src/main/resources"))))) {
            var templates = new StructureTemplateManager(resources, storage, DataFixers.getDataFixer(), BuiltInRegistries.BLOCK);
            for (String terrain : List.of("flat", "rolling", "bay")) {
                checkTown(templates, terrain);
            }
        } finally {
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    private static void checkEmblemTiles() {
        var start = new BlockPos(15, 63, 15);
        for (Direction face : Direction.values()) {
            for (int[] size : new int[][]{{1, 1}, {2, 1}, {2, 2}, {5, 5}, {10, 10}, {16, 16}}) {
                int width = size[0], height = size[1];
                var last = start.relative(TownEmblemTile.right(face), width - 1)
                        .relative(TownEmblemTile.down(face), height - 1);
                var rect = TownEmblemTile.fromCorners(last, start, face);
                require(rect != null && rect.width() == width && rect.height() == height
                                && rect.target(0, 0).equals(start.relative(face))
                                && rect.target(width - 1, height - 1).equals(last.relative(face)),
                        "emblem", "corner layout is incorrect for " + face + " / " + width + "x" + height);
                for (int row = 0; row < height; row++) for (int column = 0; column < width; column++) {
                    var tile = new TownEmblemTile(width, height, column, row);
                    float right = column + 1 == width ? 1 : new TownEmblemTile(width, height, column + 1, row).u0();
                    float bottom = row + 1 == height ? 1 : new TownEmblemTile(width, height, column, row + 1).v0();
                    require(tile.u1() == right && tile.v1() == bottom, "emblem", "image tiles have a gap");
                }
            }
            require(TownEmblemTile.fromCorners(start, start.relative(face), face) == null,
                    "emblem", "selection must stay on one plane");
        }
    }

    private static void registerBlocks() throws Exception {
        var registry = (MappedRegistry<?>) BuiltInRegistries.BLOCK;
        registry.unfreeze(true);
        var constructor = RegisterEvent.class.getDeclaredConstructor(net.minecraft.resources.ResourceKey.class,
                net.minecraft.core.Registry.class);
        constructor.setAccessible(true);
        var event = constructor.newInstance(Registries.BLOCK, registry);
        Method register = Arrays.stream(ModBlocks.BLOCKS.getClass().getSuperclass().getDeclaredMethods())
                .filter(method -> Arrays.equals(method.getParameterTypes(), new Class<?>[]{RegisterEvent.class}))
                .findFirst().orElseThrow();
        register.setAccessible(true);
        register.invoke(ModBlocks.BLOCKS, event);
        registry.freeze();
    }

    private static void checkTown(StructureTemplateManager templates, String terrain) {
        var origin = new BlockPos(10000, 72, 10000);
        int extent = 504, step = 8, grid = 127;
        int[] heights = new int[grid * grid];
        int[] ground = new int[heights.length];
        for (int i = 0; i < heights.length; i++) {
            double x = (i % grid - 63) * 8, z = (i / grid - 63) * 8;
            boolean water = terrain.equals("bay") && x >= 176 && (Math.abs(z) <= 40 || x >= 248);
            heights[i] = water ? 62 : terrain.equals("flat") ? 72
                    : 72 + (int) Math.round(5 * Math.cos(x / 85) + 5 * Math.sin(z / 86) + Math.max(0, -x - 60) * .032);
            ground[i] = water ? 48 : heights[i];
        }
        var harbor = terrain.equals("bay") ? new MarketTownHeightGrid.Harbor(176, 0, 62, Direction.EAST, 56) : null;
        var fixture = new MarketTownHeightGrid(origin, step, grid, heights, ground, extent, harbor,
                true, true, true, true, true, true, true, true);
        var plan = TownGenerationPlan.get(templates, 1048912L + terrain.hashCode(), fixture);
        var posts = plan.npcPosts();
        var routes = plan.npcRoutes();
        require(posts.containsKey("vendor") && posts.containsKey("guildmaster"), terrain, "missing civic roles");
        var vendor = posts.get("vendor");
        var guild = posts.get("guildmaster");
        require(Math.abs(vendor.getX() - origin.getX()) <= 7 && guild.getX() < origin.getX() - 14,
                terrain, "town hall must house the mayor, with the guild in the west exchange (" + vendor + ", " + guild + ")");
        for (String section : List.of("north", "south")) {
            require(routes.getOrDefault("registrar:" + section, List.of()).size() >= 2, terrain, "missing " + section + " registration route");
            for (int side : new int[]{-1, 1}) {
                require(posts.containsKey("gate_archer:" + section + ":" + side), terrain, "missing gate post " + section + ":" + side);
                require(posts.containsKey("checkpoint_archer:" + section + ":" + side), terrain, "missing checkpoint post " + section + ":" + side);
            }
        }
        require(posts.keySet().stream().filter(k -> k.startsWith("wall_archer")).count() >= 24, terrain, "not enough wall archers");
        var blocks = new TerrainSnapshot(plan, templates, fixture);
        blocks.placeAround(vendor, 8);
        blocks.placeAround(guild, 8);
        // Two large floors beside the hall: checking the east exchange detects a missing second placement.
        var east = guild.offset(88, 0, 0);
        blocks.placeAround(east, 12);
        require(blocks.open(vendor) && blocks.open(guild), terrain, "a civic NPC is inside a wall");
        require(blocks.roofAbove(vendor) && blocks.roofAbove(guild) && blocks.roofAbove(east),
                terrain, "missing civic hall or exchange: " + vendor + "=" + blocks.roofAbove(vendor) + " " + guild + "=" + blocks.roofAbove(guild) + " " + east + "=" + blocks.roofAbove(east));
        for (BlockPos door : List.of(vendor.south(4), guild.offset(-1, 0, 12), east.offset(-1, 0, 12))) {
            blocks.placeAround(door, 9);
            require(blocks.open(door.south()) && blocks.open(door.south(2)), terrain,
                    "a civic approach is blocked outside the south entrance at " + door);
        }
        var square = origin.offset(-7, TownMarketTownBuilder.marketSquareFloor(fixture) - origin.getY(), 75);
        blocks.placeAround(square, 9);
        require(blocks.at(square.above()).is(ModBlocks.TOWN_NOTICE_BOARD.get())
                        && blocks.at(square.south().above()).is(Blocks.DARK_OAK_WALL_SIGN)
                        && blocks.at(square.south().above(2)).isAir() && blocks.open(square.south(2).above()),
                terrain, "market notice is missing or its reading area is blocked at " + square);
        for (var entry : posts.entrySet()) {
            if (!entry.getKey().startsWith("gate_archer:") && !entry.getKey().startsWith("checkpoint_archer:")) continue;
            BlockPos foot = entry.getValue();
            blocks.placeAround(foot, 5);
            require(blocks.open(foot) && !blocks.at(foot.below()).isAir(), terrain,
                    entry.getKey() + " has an obstructed or missing platform at " + foot);
            require(blocks.roofAbove(foot), terrain, entry.getKey() + " is missing its oak lookout roof");
        }
        if (harbor != null) {
            var lane = origin.offset(harbor.x() + harbor.waterGate(), harbor.waterY() - origin.getY(), harbor.z());
            blocks.placeAround(lane, 15);
            for (int length = -9; length <= 9; length++) {
                var point = lane.relative(harbor.seaward(), length);
                require(blocks.at(point).is(Blocks.WATER) && blocks.at(point.below()).is(Blocks.WATER)
                                && blocks.open(point.above()), terrain, "blocked ship lane at " + point + " (" + blocks.at(point) + ", " + blocks.at(point.below()) + ", " + blocks.at(point.above()) + ")");
            }
        }
        System.out.println(terrain + " production placement: civic buildings and paired watchtowers checked");
    }

    // Sparse, deterministic terrain plus the real rotated templates and final road pass.
    // It does not simulate lighting, entity AI, block entities, or water ticks.
    private static final class TerrainSnapshot {
        private static final int MIN_Y = -64;
        private static final int HEIGHT = 384;
        private final TownGenerationPlan plan;
        private final StructureTemplateManager templates;
        private final MarketTownHeightGrid grid;
        private final Map<Long, BlockState> changes = new HashMap<>();
        private final Set<ChunkPos> visited = new HashSet<>();
        private final ProtoChunk terrainCeiling;
        private final WorldGenLevel world;

        TerrainSnapshot(TownGenerationPlan plan, StructureTemplateManager templates, MarketTownHeightGrid grid) {
            this.plan = plan;
            this.templates = templates;
            this.grid = grid;
            var biome = new Biome.BiomeBuilder().temperature(0.8F).downfall(0.4F)
                    .specialEffects(new BiomeSpecialEffects.Builder().waterColor(0x3f76e4).build())
                    .mobSpawnSettings(MobSpawnSettings.EMPTY).generationSettings(BiomeGenerationSettings.EMPTY).build();
            var factory = new PalettedContainerFactory(Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY),
                    Blocks.AIR.defaultBlockState(), null, Strategy.createForBiomes(new IdMapper<>()), Holder.direct(biome), null);
            terrainCeiling = new ProtoChunk(new ChunkPos(0, 0), UpgradeData.EMPTY,
                    LevelHeightAccessor.create(MIN_Y, HEIGHT), factory, null);
            terrainCeiling.setBlockState(new BlockPos(0, 175, 0), Blocks.OAK_LOG.defaultBlockState(), 2);
            world = (WorldGenLevel) Proxy.newProxyInstance(WorldGenLevel.class.getClassLoader(),
                    new Class<?>[]{WorldGenLevel.class}, this::invoke);
        }

        private Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            return switch (method.getName()) {
                case "getMinY" -> MIN_Y;
                case "getHeight" -> args == null ? HEIGHT : surface((Integer) args[1], (Integer) args[2]);
                case "getChunk" -> terrainCeiling;
                case "getBlockState" -> at((BlockPos) args[0]);
                case "getFluidState" -> at((BlockPos) args[0]).getFluidState();
                case "setBlock" -> {
                    changes.put(((BlockPos) args[0]).asLong(), (BlockState) args[1]);
                    yield true;
                }
                case "getBlockEntity" -> null;
                case "scheduleTick" -> null;
                default -> {
                    if (method.isDefault()) yield InvocationHandler.invokeDefault(proxy, method, args);
                    throw new UnsupportedOperationException(method.toString());
                }
            };
        }

        private int surface(int x, int z) {
            for (int y = 200; y >= MIN_Y; --y) {
                if (!at(new BlockPos(x, y, z)).isAir()) return y + 1;
            }
            return MIN_Y;
        }

        private BlockState at(BlockPos at) {
            var updated = changes.get(at.asLong());
            if (updated != null) return updated;
            int surface = grid.surfaceY(at.getX(), at.getZ());
            int depth = grid.waterDepth(at.getX(), at.getZ());
            if (at.getY() > surface) return Blocks.AIR.defaultBlockState();
            if (at.getY() > surface - depth) return Blocks.WATER.defaultBlockState();
            if (at.getY() == surface - depth) return (depth == 0 ? Blocks.GRASS_BLOCK : Blocks.GRAVEL).defaultBlockState();
            return Blocks.STONE.defaultBlockState();
        }

        private boolean open(BlockPos foot) {
            return at(foot).isAir() && at(foot.above()).isAir();
        }

        private boolean roofAbove(BlockPos foot) {
            for (int dy = 3; dy <= 15; dy++) {
                var state = at(foot.above(dy));
                if (!state.isAir() && state.getFluidState().isEmpty()) return true;
            }
            return false;
        }

        private void placeAround(BlockPos center, int radius) {
            for (int x = (center.getX() - radius) >> 4; x <= (center.getX() + radius) >> 4; x++) {
                for (int z = (center.getZ() - radius) >> 4; z <= (center.getZ() + radius) >> 4; z++) {
                    var chunk = new ChunkPos(x, z);
                    if (!visited.add(chunk)) continue;
                    plan.placeChunk(world, chunk, new BoundingBox(x * 16, MIN_Y, z * 16,
                            x * 16 + 15, MIN_Y + HEIGHT - 1, z * 16 + 15), templates);
                }
            }
        }
    }

    private static void require(boolean pass, String terrain, String reason) {
        if (!pass) throw new AssertionError(terrain + ": " + reason);
    }
}
