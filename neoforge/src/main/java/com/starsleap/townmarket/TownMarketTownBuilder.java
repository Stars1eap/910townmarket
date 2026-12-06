package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.core.Vec3i;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Builds a large, deliberately asymmetric vanilla town. The generator uses
 * different footprints, roof heights, materials and facade treatments instead
 * of repeating one house template. Only market crates and stock chests are
 * retained as functional mod blocks.
 */
final class TownMarketTownBuilder {
    static final int CITY_EDGE = 56;
    static final int WALL_EDGE = 58;
    static final int MOAT_OUTER = 66;
    static final int CITY_CLEAR_RADIUS = 68;

    private static final int[][] STALL_CENTERS = {
            {0, -25}, {13, -21}, {22, -10}, {24, 2},
            {19, 16}, {8, 24}, {-8, 24}, {-19, 16},
            {-24, 2}, {-22, -10}
    };
    private static final int[][] FUNCTION_CENTERS = {
            {-44, -44}, {44, -44}, {-44, 44}, {44, 44}
    };
    private static final int[][] HOUSE_CENTERS = createHouseCenters();
    private static final int[][] HOUSE_CHEST_OFFSETS = {{-2, -1}, {2, -1}};
    private static final int[][] CHEST_POSITIONS = {{-18, 0}, {18, 0}};
    private static final int[][] CIVIC_CHEST_OFFSETS = {
            {2, -2}, {-4, 3}, {3, 2}, {0, 4}, {3, 2}, {4, 2}
    };
    private static final List<Identifier> HOUSE_TEMPLATE_IDS = List.of(
            templateId("house/white_gable"),
            templateId("house/brick_tower"),
            templateId("house/sandstone_longhouse"),
            templateId("house/blue_cottage"),
            templateId("house/timber_loft"),
            templateId("house/stone_keep"),
            templateId("house/cherry_double_gable"),
            templateId("house/courtyard_house"),
            templateId("house/tall_painted_house"),
            templateId("house/farm_cottage"),
            templateId("house/weaver_house"),
            templateId("house/sunset_manor")
    );
    private static final List<Identifier> CIVIC_TEMPLATE_IDS = List.of(
            templateId("civic/smithy"),
            templateId("civic/inn"),
            templateId("civic/granary"),
            templateId("civic/chapel"),
            templateId("civic/barracks"),
            templateId("civic/warehouse")
    );
    private static final Identifier MARKET_FOUNTAIN =
            templateId("market/fountain");
    private static final Identifier MARKET_CANOPY =
            templateId("market/canopy");
    private static final List<Identifier> STALL_TEMPLATE_IDS = List.of(
            templateId("market/stall_red"),
            templateId("market/stall_yellow"),
            templateId("market/stall_blue"),
            templateId("market/stall_green")
    );
    private static final String[] CREST_910 = {
            "11111.01110.11111",
            "10001.00100.10001",
            "10001.00100.10001",
            "11111.00100.10001",
            "00001.00100.10001",
            "00001.00100.10001",
            "11111.01110.01110"
    };
    private static final String[] BUILDING_NAMES = {
            "铁匠铺", "旅店", "粮仓", "礼拜堂", "卫兵营房", "城镇仓库"
    };
    private static final List<String> BUILDING_LOOT = List.of(
            "chests/village/village_weaponsmith",
            "chests/village/village_house",
            "chests/village/village_butcher",
            "chests/village/village_temple",
            "chests/village/village_armorer",
            "chests/simple_dungeon"
    );
    private static final List<String> FAMILY_SURNAMES = List.of(
            "林", "白", "陶", "兰", "米", "诺", "晴", "岚",
            "赫", "伊", "鲁", "塔", "艾", "维", "洛", "瑟",
            "卡", "恩", "赛", "弥", "阿", "雷", "芙", "索"
    );
    private static final List<String> MALE_NAMES = List.of(
            "赫尔曼", "奥斯温", "罗兰", "伊恩", "卢卡", "诺亚",
            "埃德", "托马", "米洛", "奥利", "加文", "西里尔",
            "亚瑟", "莱恩", "维克", "达里安"
    );
    private static final List<String> FEMALE_NAMES = List.of(
            "米拉", "玛拉", "伊莲娜", "赛琳", "阿岚", "小满",
            "兰娜", "艾薇", "洛琳", "苏菲", "米娅", "芙蕾",
            "缇娜", "伊莎", "诺拉", "黛拉"
    );
    private static final List<String> SPECIAL_NAMES = List.of(
            "铁匠 · 赫尔曼",
            "旅店老板 · 玛拉",
            "粮仓看守 · 奥斯温",
            "司祭 · 伊莲娜",
            "卫兵队长 · 罗兰",
            "城镇管家 · 赛琳"
    );
    private static final Block[] STALL_WORKSTATIONS = {
            Blocks.COMPOSTER,
            Blocks.BARREL,
            Blocks.LOOM,
            Blocks.SMOKER,
            Blocks.CARTOGRAPHY_TABLE,
            Blocks.STONECUTTER,
            Blocks.FLETCHING_TABLE,
            Blocks.CAULDRON,
            Blocks.SMITHING_TABLE,
            Blocks.LECTERN
    };
    private static final List<ResourceKey<VillagerProfession>> STALL_PROFESSIONS =
            List.of(
                    VillagerProfession.FARMER,
                    VillagerProfession.FISHERMAN,
                    VillagerProfession.SHEPHERD,
                    VillagerProfession.BUTCHER,
                    VillagerProfession.CARTOGRAPHER,
                    VillagerProfession.MASON,
                    VillagerProfession.FLETCHER,
                    VillagerProfession.LEATHERWORKER,
                    VillagerProfession.TOOLSMITH,
                    VillagerProfession.LIBRARIAN
            );

    private TownMarketTownBuilder() {
    }

    static BlockPos build(
            BlockPos floor,
            RandomSource random,
            Setter setter,
            BoundingBox chunkBounds,
            HeightSampler heightSampler,
            TemplatePlacer templatePlacer
    ) {
        Builder city = new Builder(
                floor,
                setter,
                chunkBounds,
                heightSampler,
                templatePlacer
        );
        buildBase(city);
        buildGrandMarket(city, random);
        buildCivicDistrict(city, random);
        buildResidentialDistrict(city, random);
        buildRoadNetwork(city);
        buildFortifications(city);
        buildCrestAndSkyline(city);
        buildStructuredLandscaping(city, random);
        return floor.offset(0, 1, -10);
    }

    private static void buildBase(Builder city) {
        int radius = CITY_CLEAR_RADIUS;
        city.elevation = 0;
        city.fill(-radius, radius, 1, 34, -radius, radius,
                Blocks.AIR.defaultBlockState());
        city.fill(-radius, radius, -8, -1, -radius, radius,
                Blocks.STONE_BRICKS.defaultBlockState());
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                Block surface = Math.floorMod(x * 13 + z * 17, 9) == 0
                        ? Blocks.COARSE_DIRT
                        : Blocks.GRASS_BLOCK;
                city.setAtLevel(x, 0, z, surface.defaultBlockState());
            }
        }
        city.flatSite = true;
        for (int coordinate = -radius; coordinate <= radius; coordinate++) {
            for (int y = -20; y <= -1; y++) {
                BlockState retaining = Math.floorMod(coordinate + y, 7) == 0
                        ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                        : Blocks.STONE_BRICKS.defaultBlockState();
                city.setAtLevel(coordinate, y, -radius, retaining);
                city.setAtLevel(coordinate, y, radius,
                        Math.floorMod(coordinate - y, 9) == 0
                                ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                                : retaining);
                city.setAtLevel(-radius, y, coordinate, retaining);
                city.setAtLevel(radius, y, coordinate,
                        Math.floorMod(coordinate + y, 9) == 0
                                ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                                : retaining);
            }
        }
    }

    private static void buildRoadNetwork(Builder city) {
        paveRoad(city, -3, 3, -WALL_EDGE, -21);
        paveRoad(city, -3, 3, 21, WALL_EDGE);
        paveRoad(city, -WALL_EDGE, -21, -3, 3);
        paveRoad(city, 21, WALL_EDGE, -3, 3);

        for (int x = -36; x <= 36; x++) {
            for (int z = -36; z <= 36; z++) {
                int distanceSqr = x * x + z * z;
                if (distanceSqr >= 32 * 32 && distanceSqr <= 35 * 35) {
                    city.setGround(x, 0, z,
                            Math.floorMod(x + z, 5) == 0
                                    ? Blocks.POLISHED_ANDESITE.defaultBlockState()
                                    : Blocks.ANDESITE.defaultBlockState());
                }
            }
        }

        for (int coordinate = -50; coordinate <= 50; coordinate += 10) {
            if (Math.abs(coordinate) > 8) {
                city.set(coordinate, 1, -3, Blocks.STONE_BRICK_WALL.defaultBlockState());
                city.set(coordinate, 2, -3, Blocks.LANTERN.defaultBlockState());
                city.set(coordinate, 1, 3, Blocks.STONE_BRICK_WALL.defaultBlockState());
                city.set(coordinate, 2, 3, Blocks.LANTERN.defaultBlockState());
                city.set(-3, 1, coordinate, Blocks.STONE_BRICK_WALL.defaultBlockState());
                city.set(-3, 2, coordinate, Blocks.LANTERN.defaultBlockState());
                city.set(3, 1, coordinate, Blocks.STONE_BRICK_WALL.defaultBlockState());
                city.set(3, 2, coordinate, Blocks.LANTERN.defaultBlockState());
            }
        }
    }

    private static void paveCurve(
            Builder city,
            int x1,
            int z1,
            int x2,
            int z2,
            int width,
            int seed,
            PathStyle style
    ) {
        int steps = Math.max(2, Math.max(Math.abs(x2 - x1), Math.abs(z2 - z1)) * 2);
        for (int step = 0; step <= steps; step++) {
            double t = step / (double) steps;
            double envelope = Math.sin(Math.PI * t);
            double lateral = (
                    Math.sin(t * Math.PI * 2.7 + seed * 0.13) * 3.2
                            + Math.sin(t * Math.PI * 5.1 + seed * 0.07) * 1.1
            ) * envelope;
            int x = (int) Math.round(x1 + (x2 - x1) * t - lateral * (z2 - z1) / Math.max(1, steps / 2));
            int z = (int) Math.round(z1 + (z2 - z1) * t + lateral * (x2 - x1) / Math.max(1, steps / 2));
            int localWidth = width + (Math.floorMod(seed + step * 7, 5) == 0 ? 1 : 0);
            stampPath(city, x, z, localWidth, seed + step * 13, style);
        }
    }

    private static void paveOrganicRing(
            Builder city,
            int radius,
            int width,
            PathStyle style,
            int seed
    ) {
        for (int angle = 0; angle < 360; angle += 2) {
            double radians = Math.toRadians(angle);
            int localRadius = radius + (int) Math.round(
                    Math.sin(radians * 3.0 + seed) * 2.4
                            + Math.sin(radians * 7.0) * 0.8
            );
            int x = (int) Math.round(Math.cos(radians) * localRadius);
            int z = (int) Math.round(Math.sin(radians) * localRadius);
            stampPath(city, x, z, width, seed + angle * 19, style);
        }
    }

    private static void stampPath(
            Builder city,
            int centerX,
            int centerZ,
            int width,
            int seed,
            PathStyle style
    ) {
        int radius = Math.max(1, width / 2);
        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                int distance = Math.max(Math.abs(dx), Math.abs(dz));
                if (distance > radius) {
                    continue;
                }
                int hash = pathHash(centerX + dx, centerZ + dz, seed);
                if (distance == radius && hash < 35) {
                    continue;
                }
                int x = centerX + dx;
                int z = centerZ + dz;
                if (!city.canReserve(x, x, z, z)) {
                    continue;
                }
                city.fillGround(x, x, -2, -1, z, z,
                        hash < 24
                                ? Blocks.GRAVEL.defaultBlockState()
                                : Blocks.COBBLESTONE.defaultBlockState());
                city.clearGround(x, x, 1, 4, z, z);
                city.setGround(x, 0, z, pathBlock(style, hash));
                if (distance == radius && hash > 82) {
                    city.setGround(x, 1, z, Blocks.STONE_BRICK_SLAB.defaultBlockState());
                }
                city.reserve(x, x, z, z);
            }
        }
    }

    private static int pathHash(int x, int z, int seed) {
        return Math.floorMod(x * 73856093 ^ z * 19349663 ^ seed * 83492791, 100);
    }

    private static BlockState pathBlock(PathStyle style, int hash) {
        return switch (style) {
            case MARKET -> hash < 40
                    ? Blocks.SMOOTH_QUARTZ.defaultBlockState()
                    : hash < 65
                    ? Blocks.POLISHED_ANDESITE.defaultBlockState()
                    : hash < 85
                    ? Blocks.STONE_BRICKS.defaultBlockState()
                    : hash < 95
                    ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState()
                    : Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
            case MAIN -> hash < 57
                    ? Blocks.STONE_BRICKS.defaultBlockState()
                    : hash < 82
                    ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState()
                    : hash < 93
                    ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                    : Blocks.COARSE_DIRT.defaultBlockState();
            case ALLEY -> hash < 36
                    ? Blocks.COARSE_DIRT.defaultBlockState()
                    : hash < 62
                    ? Blocks.GRAVEL.defaultBlockState()
                    : hash < 78
                    ? Blocks.DIRT_PATH.defaultBlockState()
                    : hash < 91
                    ? Blocks.ANDESITE.defaultBlockState()
                    : Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        };
    }

    private static void placeRoadLanterns(Builder city) {
        for (int coordinate = -64; coordinate <= 64; coordinate += 8) {
            if (Math.abs(coordinate) < 8) {
                continue;
            }
            for (int[] point : new int[][]{
                    {coordinate, -38}, {coordinate, 38},
                    {-38, coordinate}, {38, coordinate},
                    {coordinate, -61}, {coordinate, 61},
                    {-61, coordinate}, {61, coordinate}
            }) {
                if (!city.canReserve(point[0], point[0], point[1], point[1])) {
                    continue;
                }
                city.setGround(point[0], 1, point[1],
                        Blocks.STRIPPED_OAK_LOG.defaultBlockState());
                city.setGround(point[0], 2, point[1],
                        Blocks.OAK_FENCE.defaultBlockState());
                city.setGround(point[0], 3, point[1],
                        Blocks.LANTERN.defaultBlockState());
                city.reserve(point[0], point[0], point[1], point[1]);
            }
        }
    }

    private static void paveRoad(Builder city, int x1, int x2, int z1, int z2) {
        city.clearGround(x1, x2, 1, 5, z1, z2);
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                boolean edge = x == x1 || x == x2 || z == z1 || z == z2;
                BlockState paving = edge
                        ? Blocks.POLISHED_ANDESITE.defaultBlockState()
                        : Math.floorMod(x * 13 + z * 7, 17) == 0
                        ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState()
                        : Math.floorMod(x * 5 + z * 11, 19) == 0
                        ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                        : Blocks.STONE_BRICKS.defaultBlockState();
                city.fillGround(x, x, -2, -1, z, z,
                        Blocks.COBBLESTONE.defaultBlockState());
                city.setGround(x, 0, z, paving);
            }
        }
    }

    private static void buildGrandMarket(Builder city, RandomSource random) {
        city.reserve(-24, 24, -24, 24);
        city.useGroundAt(-22, 22, -22, 22);
        city.padCircle(22, Blocks.STONE_BRICKS.defaultBlockState());
        city.clear(-22, 22, 1, 18, -22, 22);

        for (int x = -22; x <= 22; x++) {
            for (int z = -22; z <= 22; z++) {
                if (x * x + z * z > 22 * 22) {
                    continue;
                }
                BlockState paving = marketPaving(x, z);
                city.set(x, 0, z, paving);
                if (x * x + z * z >= 21 * 21) {
                    city.set(x, 0, z, Math.floorMod(x + z, 3) == 0
                            ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState()
                            : Blocks.POLISHED_ANDESITE.defaultBlockState());
                }
            }
        }
        placeMarketTemplate(city, MARKET_FOUNTAIN, 0, 0, Direction.SOUTH);
        placeMarketTemplate(city, MARKET_CANOPY, 0, -13, Direction.SOUTH);
        placeMarketTemplate(city, MARKET_CANOPY, 13, 0, Direction.EAST);
        placeMarketTemplate(city, MARKET_CANOPY, 0, 13, Direction.NORTH);
        placeMarketTemplate(city, MARKET_CANOPY, -13, 0, Direction.WEST);
        city.set(0, 1, -10, ModBlocks.MARKET_CRATE.get().defaultBlockState());
        city.set(0, 4, -10, Blocks.LANTERN.defaultBlockState());

        for (int index = 0; index < STALL_CENTERS.length; index++) {
            int[] stall = STALL_CENTERS[index];
            placeMarketTemplate(
                    city,
                    STALL_TEMPLATE_IDS.get(index % STALL_TEMPLATE_IDS.size()),
                    stall[0],
                    stall[1],
                    facingTowardCenter(stall[0], stall[1])
            );
        }
        for (int[] chest : CHEST_POSITIONS) {
            city.set(
                    chest[0],
                    1,
                    chest[1],
                    ModBlocks.MARKET_STOCK_CHEST.get().defaultBlockState()
                            .setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH)
            );
        }
    }

    private static boolean placeMarketTemplate(
            Builder city,
            Identifier id,
            int centerX,
            int centerZ,
            Direction facing
    ) {
        if (city.templatePlacer == null) {
            return false;
        }
        Vec3i size = city.templatePlacer.size(id);
        if (size == null) {
            return false;
        }
        Rotation rotation = rotationFor(facing);
        boolean quarterTurn = rotation == Rotation.CLOCKWISE_90
                || rotation == Rotation.COUNTERCLOCKWISE_90;
        int width = quarterTurn ? size.getZ() : size.getX();
        int depth = quarterTurn ? size.getX() : size.getZ();
        int x1 = centerX - width / 2;
        int z1 = centerZ - depth / 2;
        return city.templatePlacer.place(
                id,
                city.floor.offset(x1, city.elevation, z1),
                rotation,
                city.bounds,
                RandomSource.create(
                        city.floor.asLong() ^ (long) centerX << 32 ^ centerZ
                )
        );
    }

    private static BlockState marketPaving(int x, int z) {
        int value = Math.floorMod(x * 31 + z * 17, 20);
        if (value < 8) {
            return Blocks.STONE_BRICKS.defaultBlockState();
        }
        if (value < 14) {
            return Blocks.POLISHED_ANDESITE.defaultBlockState();
        }
        if (value < 18) {
            return Blocks.ANDESITE.defaultBlockState();
        }
        return Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
    }

    private static void buildFountain(Builder city) {
        city.fill(-6, 6, 0, 0, -6, 6, Blocks.STONE_BRICKS.defaultBlockState());
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                int distance = x * x + z * z;
                if (distance >= 20 && distance <= 36) {
                    city.set(x, 1, z, Math.floorMod(x + z, 3) == 0
                            ? Blocks.MOSSY_STONE_BRICK_WALL.defaultBlockState()
                            : Blocks.STONE_BRICK_SLAB.defaultBlockState());
                } else if (distance < 20) {
                    city.set(x, 1, z, Blocks.WATER.defaultBlockState());
                }
            }
        }
        city.fill(-1, 1, 1, 5, -1, 1, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        city.fill(-2, 2, 5, 5, -2, 2, Blocks.STONE_BRICK_SLAB.defaultBlockState());
        city.set(0, 6, 0, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        city.set(0, 7, 0, Blocks.GOLD_BLOCK.defaultBlockState());
        city.set(0, 8, 0, Blocks.CARVED_PUMPKIN.defaultBlockState());
        city.set(-1, 6, 0, Blocks.STONE_BRICK_WALL.defaultBlockState());
        city.set(1, 6, 0, Blocks.STONE_BRICK_WALL.defaultBlockState());
    }

    private static void buildOpenCanopy(Builder city, int cx, int cz) {
        city.clear(cx - 7, cx + 7, 1, 8, cz - 5, cz + 5);
        for (int x : new int[]{cx - 6, cx + 6}) {
            for (int z : new int[]{cz - 4, cz + 4}) {
                city.fill(x, x, 1, 4, z, z, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
            }
        }
        city.fill(cx - 7, cx + 7, 5, 5, cz - 5, cz + 5,
                Blocks.DARK_OAK_SLAB.defaultBlockState());
        for (int x = cx - 7; x <= cx + 7; x++) {
            for (int z = cz - 5; z <= cz + 5; z++) {
                if (Math.abs(z - cz) == 5 || Math.abs(x - cx) == 7) {
                    city.set(x, 6, z, Blocks.DARK_OAK_STAIRS.defaultBlockState()
                            .setValue(StairBlock.HALF, Half.BOTTOM)
                            .setValue(StairBlock.FACING,
                                    Math.abs(z - cz) == 5
                                            ? (z < cz ? Direction.SOUTH : Direction.NORTH)
                                            : (x < cx ? Direction.EAST : Direction.WEST)));
                }
            }
        }
        for (int x = cx - 5; x <= cx + 5; x += 2) {
            city.set(x, 7, cz, Blocks.WOOL.blue().defaultBlockState());
        }
        for (int z = cz - 3; z <= cz + 3; z += 2) {
            city.set(cx, 3, z, Blocks.LANTERN.defaultBlockState());
        }
        city.set(cx, 1, cz + 4, ModBlocks.MARKET_BANNER.get().defaultBlockState());
    }

    private static void buildMarketTower(Builder city, int x, int z, int topY) {
        city.clear(x - 3, x + 3, 1, topY + 4, z - 3, z + 3);
        city.fill(x - 3, x + 3, 1, 15, z - 3, z + 3,
                Blocks.DEEPSLATE_BRICKS.defaultBlockState());
        for (int y = 6; y <= topY; y += 5) {
            city.fill(x - 3, x + 3, y, y, z - 3, z + 3,
                    Blocks.POLISHED_BLACKSTONE.defaultBlockState());
        }
        city.fill(x - 2, x + 2, 16, 16, z - 2, z + 2,
                Blocks.DARK_OAK_SLAB.defaultBlockState());
        hipRoof(city, x - 3, x + 3, z - 3, z + 3, 17,
                Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS);
        city.fill(x, x, 22, 27, z, z, Blocks.DARK_OAK_FENCE.defaultBlockState());
        city.set(x, 28, z, Blocks.LANTERN.defaultBlockState());
        city.set(x, 12, z - 4, ModBlocks.MARKET_BANNER.get().defaultBlockState());
        city.set(x - 1, 12, z - 4, Blocks.WOOL.yellow().defaultBlockState());
        city.set(x + 1, 12, z - 4, Blocks.WOOL.yellow().defaultBlockState());
    }

    private static void buildMarketStall(
            Builder city,
            int centerX,
            int centerZ,
            int index,
            RandomSource random
    ) {
        city.clear(centerX - 4, centerX + 4, 1, 8, centerZ - 3, centerZ + 3);
        city.fill(centerX - 3, centerX + 3, 0, 0, centerZ - 2, centerZ + 2,
                Blocks.SPRUCE_PLANKS.defaultBlockState());
        for (int x : new int[]{centerX - 3, centerX + 3}) {
            for (int z : new int[]{centerZ - 2, centerZ + 2}) {
                city.fill(x, x, 1, 3, z, z, Blocks.DARK_OAK_LOG.defaultBlockState());
            }
        }
        Block awningA = switch (index % 4) {
            case 0 -> Blocks.CARPET.red();
            case 1 -> Blocks.CARPET.yellow();
            case 2 -> Blocks.CARPET.lightBlue();
            default -> Blocks.CARPET.brown();
        };
        Block awningB = index % 3 == 0 ? Blocks.CARPET.white() : Blocks.CARPET.orange();
        for (int x = centerX - 4; x <= centerX + 4; x++) {
            for (int z = centerZ - 3; z <= centerZ + 3; z++) {
                if (Math.abs(z - centerZ) <= 2 || x == centerX - 4 || x == centerX + 4) {
                    Block roof = Math.floorMod(x + z, 2) == 0 ? awningA : awningB;
                    city.set(x, 4, z, Blocks.DARK_OAK_SLAB.defaultBlockState());
                    city.set(x, 5, z, roof.defaultBlockState());
                }
            }
        }
        city.set(centerX - 2, 1, centerZ - 1,
                ModBlocks.MARKET_CRATE.get().defaultBlockState());
        city.set(centerX, 1, centerZ - 1,
                STALL_WORKSTATIONS[index].defaultBlockState());
        city.set(centerX + 2, 1, centerZ - 1,
                Blocks.BARREL.defaultBlockState());
        city.set(centerX, 1, centerZ + 2, Blocks.LANTERN.defaultBlockState());
        city.set(centerX - 2, 2, centerZ - 1,
                switch (index % 5) {
                    case 0 -> Blocks.CAKE.defaultBlockState();
                    case 1 -> Blocks.CARVED_PUMPKIN.defaultBlockState();
                    case 2 -> Blocks.MELON.defaultBlockState();
                    case 3 -> Blocks.DECORATED_POT.defaultBlockState();
                    default -> Blocks.FLOWER_POT.defaultBlockState();
                });
        city.set(centerX + 2, 2, centerZ - 1, Blocks.HAY_BLOCK.defaultBlockState());
        city.set(centerX, 1, centerZ + 3, ModBlocks.MARKET_BANNER.get().defaultBlockState());
        city.set(centerX - 3, 1, centerZ + 3, Blocks.CARPET.blue().defaultBlockState());
        city.set(centerX + 3, 1, centerZ + 3, Blocks.CARPET.yellow().defaultBlockState());
    }

    private static void buildCivicDistrict(Builder city, RandomSource random) {
        for (int index = 0; index < FUNCTION_CENTERS.length; index++) {
            int[] center = FUNCTION_CENTERS[index];
            placeTemplateBuilding(
                    city,
                    CIVIC_TEMPLATE_IDS.get(index),
                    center[0],
                    center[1],
                    facingTowardCenter(center[0], center[1]),
                    random,
                    30
            );
        }
    }

    private static void buildCivicBuilding(
            Builder city,
            int centerX,
            int centerZ,
            int index,
            RandomSource random
    ) {
        int halfX = switch (index) {
            case 1, 4, 5 -> 7;
            case 2 -> 6;
            default -> 6;
        };
        int halfZ = switch (index) {
            case 1 -> 5;
            case 3 -> 7;
            default -> 5;
        };
        int wallHeight = switch (index) {
            case 1 -> 12;
            case 3 -> 11;
            case 4 -> 9;
            default -> 8;
        };
        Block wall = switch (index) {
            case 0 -> Blocks.STONE_BRICKS;
            case 1 -> Blocks.DYED_TERRACOTTA.white();
            case 2 -> Blocks.SPRUCE_PLANKS;
            case 3 -> Blocks.SMOOTH_SANDSTONE;
            case 4 -> Blocks.DEEPSLATE_BRICKS;
            default -> Blocks.BRICKS;
        };
        Block roof = switch (index) {
            case 1, 4 -> Blocks.DARK_OAK_PLANKS;
            case 2 -> Blocks.SPRUCE_PLANKS;
            case 3 -> Blocks.DYED_TERRACOTTA.blue();
            default -> Blocks.DEEPSLATE_TILES;
        };
        Direction facing = facingTowardCenter(centerX, centerZ);
        buildHouseShell(city, centerX, centerZ, halfX, halfZ, wallHeight, wall, facing, random);
        boolean alongX = random.nextBoolean();
        gableRoof(city, centerX, centerZ, halfX, halfZ, wallHeight + 1, alongX, roof);

        switch (index) {
            case 0 -> buildSmithyDetails(city, centerX, centerZ, halfX, halfZ, facing);
            case 1 -> buildInnDetails(city, centerX, centerZ, halfX, halfZ, facing);
            case 2 -> buildGranaryDetails(city, centerX, centerZ, facing);
            case 3 -> buildChapelDetails(city, centerX, centerZ, facing);
            case 4 -> buildBarracksDetails(city, centerX, centerZ, halfX, halfZ, facing);
            case 5 -> buildStorehouseDetails(city, centerX, centerZ, halfX, halfZ, facing);
            default -> {
            }
        }
    }

    private static void buildSmithyDetails(
            Builder city, int cx, int cz, int halfX, int halfZ, Direction facing
    ) {
        int chimneyX = cx + halfX - 1;
        int chimneyZ = cz + halfZ - 1;
        city.fill(chimneyX, chimneyX, 1, 15, chimneyZ, chimneyZ,
                Blocks.BRICKS.defaultBlockState());
        city.set(chimneyX, 16, chimneyZ, Blocks.CAMPFIRE.defaultBlockState());
        city.fill(cx - 5, cx - 2, 6, 6, cz - 5, cz - 2,
                Blocks.SPRUCE_SLAB.defaultBlockState());
        city.set(cx - 3, 1, cz - 2, Blocks.ANVIL.defaultBlockState());
        city.set(cx - 1, 1, cz - 2, Blocks.SMITHING_TABLE.defaultBlockState());
        city.set(cx + 1, 1, cz - 2, Blocks.GRINDSTONE.defaultBlockState());
        city.set(cx + 2, 1, cz + 2, Blocks.CAULDRON.defaultBlockState());
        placeFacadeBanner(city, cx, cz, halfX, halfZ, facing, 3);
    }

    private static void buildInnDetails(
            Builder city, int cx, int cz, int halfX, int halfZ, Direction facing
    ) {
        int frontX = facing == Direction.EAST ? cx + halfX
                : facing == Direction.WEST ? cx - halfX : cx;
        int frontZ = facing == Direction.SOUTH ? cz + halfZ
                : facing == Direction.NORTH ? cz - halfZ : cz;
        if (facing.getAxis() == Direction.Axis.X) {
            city.fill(frontX, frontX, 4, 4, cz - 4, cz + 4,
                    Blocks.DARK_OAK_SLAB.defaultBlockState());
            city.fill(frontX, frontX, 5, 5, cz - 4, cz + 4,
                    Blocks.DARK_OAK_FENCE.defaultBlockState());
        } else {
            city.fill(cx - 4, cx + 4, 4, 4, frontZ, frontZ,
                    Blocks.DARK_OAK_SLAB.defaultBlockState());
            city.fill(cx - 4, cx + 4, 5, 5, frontZ, frontZ,
                    Blocks.DARK_OAK_FENCE.defaultBlockState());
        }
        city.fill(cx + halfX + 1, cx + halfX + 1, 1, 14, cz - 1, cz - 1,
                Blocks.DARK_OAK_FENCE.defaultBlockState());
        city.set(cx + halfX + 2, 13, cz - 1, Blocks.LANTERN.defaultBlockState());
        city.set(cx + halfX + 2, 12, cz - 1, Blocks.WOOL.red().defaultBlockState());
        for (int x = cx - 2; x <= cx + 2; x += 2) {
            placeBed(city, x, cz - halfZ + 2, 1, facing);
        }
        city.set(cx, 1, cz + 2, Blocks.BARREL.defaultBlockState());
        placeFacadeBanner(city, cx, cz, halfX, halfZ, facing, 4);
    }

    private static void buildGranaryDetails(
            Builder city, int cx, int cz, Direction facing
    ) {
        int siloX = cx + 9;
        int siloZ = cz - 2;
        city.clear(siloX - 3, siloX + 3, 1, 24, siloZ - 3, siloZ + 3);
        for (int y = 1; y <= 14; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (x * x + z * z >= 4 || y == 1 || y == 13) {
                        city.set(siloX + x, y, siloZ + z,
                                Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                    }
                }
            }
        }
        for (int layer = 0; layer < 3; layer++) {
            int radius = 2 - layer;
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    city.set(siloX + x, 14 + layer, siloZ + z,
                            Blocks.SPRUCE_PLANKS.defaultBlockState());
                }
            }
        }
        city.fill(cx - 5, cx + 5, 1, 1, cz - 4, cz + 4,
                Blocks.HAY_BLOCK.defaultBlockState());
        city.fill(cx - 5, cx + 5, 2, 2, cz - 4, cz - 3,
                Blocks.HAY_BLOCK.defaultBlockState());
        city.fill(cx - 4, cx + 4, 2, 2, cz + 3, cz + 3,
                Blocks.BARREL.defaultBlockState());
        city.set(cx, 6, cz - 7, Blocks.WOOL.yellow().defaultBlockState());
        city.set(cx - 1, 5, cz - 7, Blocks.WOOL.yellow().defaultBlockState());
        city.set(cx + 1, 5, cz - 7, Blocks.WOOL.yellow().defaultBlockState());
        placeFacadeBanner(city, cx, cz, 6, 5, facing, 3);
    }

    private static void buildChapelDetails(
            Builder city, int cx, int cz, Direction facing
    ) {
        int towerZ = facing == Direction.SOUTH ? cz + 7 : cz - 7;
        city.clear(cx - 3, cx + 3, 12, 30, towerZ - 3, towerZ + 3);
        city.fill(cx - 3, cx + 3, 1, 24, towerZ - 3, towerZ + 3,
                Blocks.SMOOTH_SANDSTONE.defaultBlockState());
        for (int y = 4; y <= 20; y += 5) {
            city.fill(cx - 3, cx + 3, y, y, towerZ - 3, towerZ + 3,
                    Blocks.CALCITE.defaultBlockState());
        }
        for (int layer = 0; layer < 3; layer++) {
            int radius = 3 - layer;
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    city.set(cx + x, 25 + layer, towerZ + z,
                            Blocks.DYED_TERRACOTTA.blue().defaultBlockState());
                }
            }
        }
        city.fill(cx, cx, 28, 32, towerZ, towerZ,
                Blocks.DARK_OAK_FENCE.defaultBlockState());
        city.set(cx, 33, towerZ, Blocks.LANTERN.defaultBlockState());
        for (int z = cz - 5; z <= cz + 5; z += 3) {
            city.set(cx - 6, 4, z, Blocks.STAINED_GLASS_PANE.blue().defaultBlockState());
            city.set(cx + 6, 4, z, Blocks.STAINED_GLASS_PANE.blue().defaultBlockState());
        }
        city.set(cx, 1, cz, Blocks.LECTERN.defaultBlockState());
        placeFacadeBanner(city, cx, cz, 5, 7, facing, 4);
    }

    private static void buildBarracksDetails(
            Builder city, int cx, int cz, int halfX, int halfZ, Direction facing
    ) {
        for (int z = cz - halfZ; z <= cz + halfZ; z++) {
            city.set(cx - halfX, 10, z, Blocks.STONE_BRICK_WALL.defaultBlockState());
            city.set(cx + halfX, 10, z, Blocks.STONE_BRICK_WALL.defaultBlockState());
        }
        for (int x = cx - halfX; x <= cx + halfX; x++) {
            if (Math.floorMod(x, 2) == 0) {
                city.set(x, 10, cz - halfZ, Blocks.STONE_BRICK_WALL.defaultBlockState());
                city.set(x, 10, cz + halfZ, Blocks.STONE_BRICK_WALL.defaultBlockState());
            }
        }
        city.set(cx - 4, 1, cz + 2, Blocks.BARREL.defaultBlockState());
        city.set(cx - 2, 1, cz + 2, Blocks.BARREL.defaultBlockState());
        city.set(cx + 3, 1, cz - 2, Blocks.CHEST.defaultBlockState());
        city.set(cx + 4, 1, cz - 2, Blocks.CHEST.defaultBlockState());
        placeFacadeBanner(city, cx, cz, halfX, halfZ, facing, 4);
        placeFacadeBanner(city, cx, cz, halfX, halfZ, facing, 6);
    }

    private static void buildStorehouseDetails(
            Builder city, int cx, int cz, int halfX, int halfZ, Direction facing
    ) {
        city.fill(cx - 5, cx + 5, 6, 6, cz - 4, cz + 4,
                Blocks.DARK_OAK_PLANKS.defaultBlockState());
        city.fill(cx - 5, cx + 5, 7, 7, cz - 4, cz + 4,
                Blocks.DARK_OAK_SLAB.defaultBlockState());
        for (int x = -4; x <= 4; x += 2) {
            city.set(cx + x, 1, cz - 3, Blocks.BARREL.defaultBlockState());
            city.set(cx + x, 1, cz + 3, Blocks.CHEST.defaultBlockState());
        }
        city.fill(cx + halfX + 2, cx + halfX + 2, 1, 9, cz, cz,
                Blocks.DARK_OAK_FENCE.defaultBlockState());
        city.fill(cx + halfX + 3, cx + halfX + 7, 10, 10, cz, cz,
                Blocks.DARK_OAK_FENCE.defaultBlockState());
        city.set(cx + halfX + 7, 9, cz, Blocks.LANTERN.defaultBlockState());
        city.set(cx + halfX + 7, 8, cz, Blocks.HAY_BLOCK.defaultBlockState());
        placeFacadeBanner(city, cx, cz, halfX, halfZ, facing, 3);
    }

    private static void buildResidentialDistrict(Builder city, RandomSource random) {
        for (int index = 0; index < HOUSE_CENTERS.length; index++) {
            int[] center = HOUSE_CENTERS[index];
            int jitterX = random.nextInt(3) - 1;
            int jitterZ = random.nextInt(3) - 1;
            int cx = center[0] + jitterX;
            int cz = center[1] + jitterZ;
            int templateIndex = Math.floorMod(
                    index * 5 + random.nextInt(3),
                    HOUSE_TEMPLATE_IDS.size()
            );
            placeTemplateBuilding(
                    city,
                    HOUSE_TEMPLATE_IDS.get(templateIndex),
                    cx,
                    cz,
                    facingTowardCenter(cx, cz),
                    random,
                    22
            );
        }
    }

    private static boolean placeTemplateBuilding(
            Builder city,
            Identifier id,
            int centerX,
            int centerZ,
            Direction facing,
            RandomSource random,
            int clearHeight
    ) {
        if (city.templatePlacer == null) {
            return false;
        }
        Vec3i size = city.templatePlacer.size(id);
        if (size == null || size.getX() <= 0 || size.getZ() <= 0) {
            return false;
        }
        Rotation rotation = rotationFor(facing);
        boolean quarterTurn = rotation == Rotation.CLOCKWISE_90
                || rotation == Rotation.COUNTERCLOCKWISE_90;
        int width = quarterTurn ? size.getZ() : size.getX();
        int depth = quarterTurn ? size.getX() : size.getZ();
        int x1 = centerX - width / 2;
        int z1 = centerZ - depth / 2;
        int x2 = x1 + width - 1;
        int z2 = z1 + depth - 1;
        if (!city.canReserve(x1 - 2, x2 + 3, z1 - 2, z2 + 4)) {
            return false;
        }
        city.reserve(x1 - 2, x2 + 3, z1 - 2, z2 + 4);
        int top = city.maxGround(x1, x2, z1, z2);
        city.prepareFootprint(x1, x2, z1, z2, top, clearHeight);
        BlockPos origin = city.floor.offset(x1, top, z1);
        return city.templatePlacer.place(
                id,
                origin,
                rotation,
                city.bounds,
                random
        );
    }

    private static Rotation rotationFor(Direction facing) {
        return switch (facing) {
            case SOUTH -> Rotation.NONE;
            case EAST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    static TemplatePlacer templatePlacer(ServerLevelAccessor accessor) {
        var manager = accessor.getLevel().getStructureTemplateManager();
        return new TemplatePlacer() {
            @Override
            public Vec3i size(Identifier id) {
                return manager.get(id)
                        .map(template -> template.getSize())
                        .orElse(null);
            }

            @Override
            public boolean place(
                    Identifier id,
                    BlockPos origin,
                    Rotation rotation,
                    BoundingBox chunkBounds,
                    RandomSource random
            ) {
                return manager.get(id).map(template -> {
                    StructurePlaceSettings settings = new StructurePlaceSettings()
                            .setRotation(rotation)
                            .setBoundingBox(chunkBounds)
                            .setIgnoreEntities(true)
                            .setKnownShape(true)
                            .setRandom(random);
                    BlockPos adjusted = template.getZeroPositionWithTransform(
                            origin,
                            net.minecraft.world.level.block.Mirror.NONE,
                            rotation
                    );
                    template.placeInWorld(
                            accessor,
                            adjusted,
                            adjusted,
                            settings,
                            random,
                            2
                    );
                    return true;
                }).orElse(false);
            }
        };
    }

    private static void buildResidentialHouse(
            Builder city,
            int cx,
            int cz,
            int index,
            int type,
            RandomSource random
    ) {
        int halfX = switch (type) {
            case 1 -> 4;
            case 2 -> 6;
            default -> 5;
        };
        int halfZ = switch (type) {
            case 1 -> 5;
            case 2 -> 4;
            default -> 4;
        };
        int wallHeight = switch (type) {
            case 1 -> 10;
            case 2 -> 7;
            default -> 8;
        };
        Block wall = switch (type) {
            case 0 -> Blocks.DYED_TERRACOTTA.white();
            case 1 -> Blocks.BRICKS;
            case 2 -> Blocks.SMOOTH_SANDSTONE;
            default -> Blocks.DYED_TERRACOTTA.lightBlue();
        };
        Block roof = switch (random.nextInt(4)) {
            case 0 -> Blocks.DARK_OAK_PLANKS;
            case 1 -> Blocks.SPRUCE_PLANKS;
            case 2 -> Blocks.DEEPSLATE_TILES;
            default -> Blocks.DYED_TERRACOTTA.blue();
        };
        Direction facing = facingTowardCenter(cx, cz);
        buildHouseShell(city, cx, cz, halfX, halfZ, wallHeight, wall, facing, random);
        boolean alongX = type == 1 ? false : type == 2 ? true : random.nextBoolean();
        gableRoof(city, cx, cz, halfX, halfZ, wallHeight + 1, alongX, roof);

        if (type == 0) {
            buildDormer(city, cx, cz, facing, wallHeight + 2, roof);
            buildBalcony(city, cx, cz, halfX, halfZ, facing, 4);
        } else if (type == 1) {
            city.fill(cx - 2, cx + 2, wallHeight + 4, wallHeight + 8,
                    cz - 2, cz + 2, Blocks.DARK_OAK_PLANKS.defaultBlockState());
            hipRoof(city, cx - 3, cx + 3, cz - 3, cz + 3,
                    wallHeight + 9, Blocks.SPRUCE_PLANKS, roof);
            city.set(cx, wallHeight + 13, cz, Blocks.LANTERN.defaultBlockState());
        } else if (type == 2) {
            buildDormer(city, cx - 3, cz, facing, wallHeight + 2, roof);
            buildDormer(city, cx + 3, cz, facing, wallHeight + 2, roof);
        } else {
            buildBalcony(city, cx, cz, halfX, halfZ, facing, 3);
            city.fill(cx - halfX + 1, cx - halfX + 1, 1, 5,
                    cz - halfZ + 1, cz - halfZ + 1,
                    Blocks.BRICKS.defaultBlockState());
        }
        city.set(cx, 1, cz, Blocks.LANTERN.defaultBlockState());
        city.set(cx - 2, 1, cz + 2, Blocks.BARREL.defaultBlockState());
        placeBed(city, cx + 1, cz - 1, 0, facing);
        city.set(cx - 2, 1, cz - 1, Blocks.WOOL.red().defaultBlockState());
        city.set(cx + 2, 1, cz + 1, Blocks.CHEST.defaultBlockState());
    }

    private static void buildHouseShell(
            Builder city,
            int cx,
            int cz,
            int halfX,
            int halfZ,
            int wallHeight,
            Block wall,
            Direction facing,
            RandomSource random
    ) {
        int x1 = cx - halfX;
        int x2 = cx + halfX;
        int z1 = cz - halfZ;
        int z2 = cz + halfZ;
        city.clear(x1 - 2, x2 + 2, 1, wallHeight + 8, z1 - 2, z2 + 2);
        city.fill(x1, x2, 0, 0, z1, z2, Blocks.DARK_OAK_PLANKS.defaultBlockState());

        int doorX = facing == Direction.EAST ? x2
                : facing == Direction.WEST ? x1 : cx;
        int doorZ = facing == Direction.SOUTH ? z2
                : facing == Direction.NORTH ? z1 : cz;
        for (int y = 1; y <= wallHeight; y++) {
            for (int x = x1; x <= x2; x++) {
                for (int z = z1; z <= z2; z++) {
                    boolean edge = x == x1 || x == x2 || z == z1 || z == z2;
                    if (!edge) {
                        continue;
                    }
                    boolean corner = (x == x1 || x == x2) && (z == z1 || z == z2);
                    boolean sideDoor = facing.getAxis() == Direction.Axis.X
                            ? x == doorX && z == doorZ
                            : z == doorZ && x == doorX;
                    if (sideDoor && y <= 2) {
                        city.set(x, y, z, Blocks.AIR.defaultBlockState());
                        continue;
                    }
                    boolean doorWide = facing.getAxis() == Direction.Axis.X
                            ? x == doorX && Math.abs(z - doorZ) <= 1
                            : z == doorZ && Math.abs(x - doorX) <= 1;
                    if (doorWide && y <= 2) {
                        city.set(x, y, z, Blocks.AIR.defaultBlockState());
                        continue;
                    }
                    boolean window = !corner
                            && (y == 3 || y == Math.max(3, wallHeight - 2))
                            && Math.floorMod(x * 3 + z * 5 + y, 4) != 0;
                    if (window) {
                        city.set(x, y, z,
                                Blocks.STAINED_GLASS_PANE.gray().defaultBlockState());
                        continue;
                    }
                    boolean beam = corner
                            || y == 1
                            || y == 4
                            || y == wallHeight
                            || Math.floorMod(x + z, 5) == 0;
                    city.set(x, y, z, beam
                            ? Blocks.DARK_OAK_LOG.defaultBlockState()
                            : wall.defaultBlockState());
                }
            }
        }
        if (wallHeight >= 8) {
            city.fill(x1 + 1, x2 - 1, 4, 4, z1 + 1, z2 - 1,
                    Blocks.SPRUCE_SLAB.defaultBlockState());
            city.set(x1 + 1, 1, z1 + 1, Blocks.SPRUCE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, facing));
            city.set(x1 + 2, 2, z1 + 1, Blocks.SPRUCE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, facing));
            city.set(x1 + 3, 3, z1 + 1, Blocks.SPRUCE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, facing));
        }
        Block path = random.nextBoolean() ? Blocks.ANDESITE : Blocks.POLISHED_ANDESITE;
        if (facing.getAxis() == Direction.Axis.X) {
            int outsideX = facing == Direction.EAST ? x2 + 1 : x1 - 1;
            city.fill(outsideX, outsideX, 0, 0, doorZ - 1, doorZ + 1,
                    path.defaultBlockState());
        } else {
            int outsideZ = facing == Direction.SOUTH ? z2 + 1 : z1 - 1;
            city.fill(doorX - 1, doorX + 1, 0, 0, outsideZ, outsideZ,
                    path.defaultBlockState());
        }
    }

    private static void gableRoof(
            Builder city,
            int cx,
            int cz,
            int halfX,
            int halfZ,
            int baseY,
            boolean alongX,
            Block roof
    ) {
        int layers = alongX ? halfZ : halfX;
        for (int layer = 0; layer <= layers; layer++) {
            int y = baseY + layer;
            if (alongX) {
                int zA = cz - halfZ + layer;
                int zB = cz + halfZ - layer;
                for (int x = cx - halfX - 1; x <= cx + halfX + 1; x++) {
                    city.set(x, y, zA, roof.defaultBlockState());
                    city.set(x, y, zB, roof.defaultBlockState());
                    if (layer == layers) {
                        city.set(x, y + 1, zA, Blocks.DARK_OAK_SLAB.defaultBlockState());
                    }
                }
            } else {
                int xA = cx - halfX + layer;
                int xB = cx + halfX - layer;
                for (int z = cz - halfZ - 1; z <= cz + halfZ + 1; z++) {
                    city.set(xA, y, z, roof.defaultBlockState());
                    city.set(xB, y, z, roof.defaultBlockState());
                    if (layer == layers) {
                        city.set(xA, y + 1, z, Blocks.DARK_OAK_SLAB.defaultBlockState());
                    }
                }
            }
        }
    }

    private static void hipRoof(
            Builder city,
            int x1,
            int x2,
            int z1,
            int z2,
            int baseY,
            Block eave,
            Block roof
    ) {
        int layers = Math.min(x2 - x1, z2 - z1) / 2;
        city.fill(x1 - 1, x2 + 1, baseY, baseY, z1 - 1, z2 + 1,
                eave.defaultBlockState());
        for (int layer = 1; layer <= layers; layer++) {
            int y = baseY + layer;
            int ax1 = x1 + layer - 1;
            int ax2 = x2 - layer + 1;
            int az1 = z1 + layer - 1;
            int az2 = z2 - layer + 1;
            city.fill(ax1, ax2, y, y, az1, az1, roof.defaultBlockState());
            city.fill(ax1, ax2, y, y, az2, az2, roof.defaultBlockState());
            city.fill(ax1, ax1, y, y, az1, az2, roof.defaultBlockState());
            city.fill(ax2, ax2, y, y, az1, az2, roof.defaultBlockState());
        }
        city.fill(
                (x1 + x2) / 2, (x1 + x2) / 2,
                baseY + layers + 1, baseY + layers + 1,
                (z1 + z2) / 2, (z1 + z2) / 2,
                Blocks.DARK_OAK_SLAB.defaultBlockState()
        );
    }

    private static void buildDormer(
            Builder city,
            int cx,
            int cz,
            Direction facing,
            int y,
            Block roof
    ) {
        int x = facing == Direction.EAST ? cx + 4
                : facing == Direction.WEST ? cx - 4 : cx;
        int z = facing == Direction.SOUTH ? cz + 4
                : facing == Direction.NORTH ? cz - 4 : cz;
        city.fill(x - 1, x + 1, y, y + 2, z - 1, z + 1,
                Blocks.DYED_TERRACOTTA.white().defaultBlockState());
        city.set(x, y + 1, z, Blocks.STAINED_GLASS_PANE.gray().defaultBlockState());
        city.fill(x - 1, x + 1, y + 3, y + 3, z - 1, z + 1,
                roof.defaultBlockState());
    }

    private static void buildBalcony(
            Builder city,
            int cx,
            int cz,
            int halfX,
            int halfZ,
            Direction facing,
            int y
    ) {
        if (facing.getAxis() == Direction.Axis.X) {
            int x = facing == Direction.EAST ? cx + halfX + 1 : cx - halfX - 1;
            city.fill(x, x, y, y, cz - 3, cz + 3,
                    Blocks.DARK_OAK_SLAB.defaultBlockState());
            city.fill(x, x, y + 1, y + 1, cz - 3, cz + 3,
                    Blocks.DARK_OAK_FENCE.defaultBlockState());
        } else {
            int z = facing == Direction.SOUTH ? cz + halfZ + 1 : cz - halfZ - 1;
            city.fill(cx - 3, cx + 3, y, y, z, z,
                    Blocks.DARK_OAK_SLAB.defaultBlockState());
            city.fill(cx - 3, cx + 3, y + 1, y + 1, z, z,
                    Blocks.DARK_OAK_FENCE.defaultBlockState());
        }
    }

    private static void buildFortifications(Builder city) {
        for (int coordinate = -CITY_EDGE; coordinate <= CITY_EDGE; coordinate++) {
            if (Math.abs(coordinate) <= 7) {
                continue;
            }
            int wave = 0;
            for (int offset = 0; offset < 2; offset++) {
                buildAdaptiveWallCell(city, coordinate, -WALL_EDGE + wave + offset, Direction.NORTH, offset);
                buildAdaptiveWallCell(city, coordinate, WALL_EDGE + wave + offset, Direction.SOUTH, offset);
                buildAdaptiveWallCell(city, -WALL_EDGE + wave + offset, coordinate, Direction.WEST, offset);
                buildAdaptiveWallCell(city, WALL_EDGE + wave + offset, coordinate, Direction.EAST, offset);
            }
            if (Math.floorMod(coordinate, 12) == 0) {
                city.setGround(coordinate, 0, -WALL_EDGE + wave - 1,
                        Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
                city.setGround(coordinate, 1, -WALL_EDGE + wave - 1,
                        Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
                city.setGround(coordinate, 2, -WALL_EDGE + wave - 1,
                        Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
                city.setGround(coordinate, 3, -WALL_EDGE + wave - 1,
                        Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
                city.setGround(coordinate, 4, -WALL_EDGE + wave - 1,
                        Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
                city.setGround(coordinate, 5, -WALL_EDGE + wave - 1,
                        Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
                city.setGround(coordinate, 6, -WALL_EDGE + wave - 1,
                        Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
                city.setGround(coordinate, 7, -WALL_EDGE + wave - 1,
                        Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
                city.setGround(coordinate, 8, -WALL_EDGE + wave - 1,
                        Blocks.STONE_BRICK_WALL.defaultBlockState());
            }
        }
        for (int coordinate = -CITY_EDGE; coordinate <= CITY_EDGE; coordinate += 2) {
            if (Math.abs(coordinate) <= 7) {
                continue;
            }
            int battlementY = Math.floorMod(coordinate, 6) == 0 ? 9 : 8;
            int wave = 0;
            city.setGround(coordinate, battlementY, -WALL_EDGE + wave,
                    Blocks.STONE_BRICK_WALL.defaultBlockState());
            city.setGround(coordinate, battlementY, WALL_EDGE + wave + 1,
                    Blocks.STONE_BRICK_WALL.defaultBlockState());
            city.setGround(-WALL_EDGE + wave, battlementY, coordinate,
                    Blocks.STONE_BRICK_WALL.defaultBlockState());
            city.setGround(WALL_EDGE + wave + 1, battlementY, coordinate,
                    Blocks.STONE_BRICK_WALL.defaultBlockState());
        }
        for (int x : new int[]{-WALL_EDGE, WALL_EDGE}) {
            for (int z : new int[]{-WALL_EDGE, WALL_EDGE}) {
                buildWallTower(city, x, z);
            }
        }
        for (int[] gate : new int[][]{{0, -WALL_EDGE}, {0, WALL_EDGE},
                {-WALL_EDGE, 0}, {WALL_EDGE, 0}}) {
            buildGatehouse(city, gate[0], gate[1]);
        }
    }

    private static void buildAdaptiveWallCell(
            Builder city,
            int x,
            int z,
            Direction outward,
            int layer
    ) {
        int damage = 100;
        for (int y = -2; y <= 7; y++) {
            BlockState state;
            if (y <= 1) {
                state = wallFoundation(x + y, z - y);
            } else if (y <= 7) {
                state = wallBlock(x + y, z - y);
            } else {
                state = Blocks.STONE_BRICK_SLAB.defaultBlockState();
            }
            boolean broken = layer == 1 && damage < 7 && y >= 4 && y <= 6;
            if (broken) {
                city.setGround(x, y, z, Blocks.AIR.defaultBlockState());
                if (y == 4) {
                    city.setGround(
                            x + outward.getStepX(),
                            1,
                            z + outward.getStepZ(),
                            Math.floorMod(damage, 2) == 0
                                    ? Blocks.COBBLESTONE.defaultBlockState()
                                    : Blocks.GRAVEL.defaultBlockState()
                    );
                }
            } else {
                city.setGround(x, y, z, state);
            }
        }
        city.setGround(x, 0, z, wallFoundation(x, z));
    }

    private static BlockState wallFoundation(int a, int b) {
        int hash = Math.floorMod(a * 19 + b * 31, 13);
        if (hash < 3) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        if (hash < 5) return Blocks.COBBLESTONE.defaultBlockState();
        return Blocks.STONE_BRICKS.defaultBlockState();
    }

    private static void buildWallTower(Builder city, int cx, int cz) {
        city.useGroundAt(cx - 6, cx + 6, cz - 6, cz + 6);
        city.pad(cx - 4, cx + 4, cz - 4, cz + 4,
                Blocks.COBBLESTONE.defaultBlockState());
        city.clear(cx - 5, cx + 5, 1, 28, cz - 5, cz + 5);
        for (int y = 1; y <= 20; y++) {
            BlockState wallState = Math.floorMod(y, 6) == 0
                    ? Blocks.STONE_BRICKS.defaultBlockState()
                    : Math.floorMod(y, 6) == 3
                    ? Blocks.CHISELED_DEEPSLATE.defaultBlockState()
                    : Blocks.DEEPSLATE_BRICKS.defaultBlockState();
            for (int x = cx - 4; x <= cx + 4; x++) {
                for (int z = cz - 4; z <= cz + 4; z++) {
                    boolean edge = x == cx - 4 || x == cx + 4
                            || z == cz - 4 || z == cz + 4;
                    if (edge) {
                        city.set(x, y, z, wallState);
                    }
                }
            }
        }
        for (int y : new int[]{12, 16}) {
            city.clear(cx - 1, cx + 1, y, y + 1, cz - 4, cz - 4);
            city.clear(cx - 1, cx + 1, y, y + 1, cz + 4, cz + 4);
            city.clear(cx - 4, cx - 4, y, y + 1, cz - 1, cz + 1);
            city.clear(cx + 4, cx + 4, y, y + 1, cz - 1, cz + 1);
        }
        city.fill(cx - 5, cx + 5, 19, 19, cz - 5, cz + 5,
                Blocks.STONE_BRICKS.defaultBlockState());
        for (int x = cx - 5; x <= cx + 5; x++) {
            for (int z = cz - 5; z <= cz + 5; z++) {
                if ((Math.abs(x - cx) == 5 && Math.floorMod(z, 2) == 0)
                        || (Math.abs(z - cz) == 5 && Math.floorMod(x, 2) == 0)) {
                    city.set(x, 20, z, Blocks.STONE_BRICK_WALL.defaultBlockState());
                }
            }
        }
        hipRoof(city, cx - 4, cx + 4, cz - 4, cz + 4, 21,
                Blocks.DARK_OAK_PLANKS, Blocks.DYED_TERRACOTTA.blue());
        city.fill(cx, cx, 23, 28, cz, cz, Blocks.DARK_OAK_FENCE.defaultBlockState());
        city.set(cx, 29, cz, Blocks.LANTERN.defaultBlockState());
        city.set(cx, 15, cz - 5, ModBlocks.MARKET_BANNER.get().defaultBlockState());
    }

    private static void buildGatehouse(Builder city, int cx, int cz) {
        boolean eastWest = cx != 0;
        int halfX = eastWest ? 4 : 10;
        int halfZ = eastWest ? 10 : 4;
        city.useGroundAt(cx - halfX - 1, cx + halfX + 1,
                cz - halfZ - 1, cz + halfZ + 1);
        city.pad(cx - halfX, cx + halfX, cz - halfZ, cz + halfZ,
                Blocks.STONE_BRICKS.defaultBlockState());
        city.clear(cx - halfX - 1, cx + halfX + 1,
                1, 25, cz - halfZ - 1, cz + halfZ + 1);
        for (int y = 1; y <= 18; y++) {
            BlockState wallState = y >= 12
                    ? Blocks.STONE_BRICKS.defaultBlockState()
                    : Blocks.DEEPSLATE_BRICKS.defaultBlockState();
            for (int x = cx - halfX; x <= cx + halfX; x++) {
                for (int z = cz - halfZ; z <= cz + halfZ; z++) {
                    boolean edge = x == cx - halfX || x == cx + halfX
                            || z == cz - halfZ || z == cz + halfZ;
                    if (edge) {
                        city.set(x, y, z, wallState);
                    }
                }
            }
        }
        if (eastWest) {
            city.clear(cx - halfX, cx + halfX, 1, 7,
                    cz - 5, cz + 5);
        } else {
            city.clear(cx - 5, cx + 5, 1, 7,
                    cz - halfZ, cz + halfZ);
        }
        city.fill(cx - halfX - 1, cx + halfX + 1, 19, 19,
                cz - halfZ - 1, cz + halfZ + 1,
                Blocks.STONE_BRICK_SLAB.defaultBlockState());
        if (eastWest) {
            for (int z = cz - halfZ; z <= cz + halfZ; z += 2) {
                city.set(cx - halfX, 20, z,
                        Blocks.STONE_BRICK_WALL.defaultBlockState());
                city.set(cx + halfX, 20, z,
                        Blocks.STONE_BRICK_WALL.defaultBlockState());
            }
        } else {
            for (int x = cx - halfX; x <= cx + halfX; x += 2) {
                city.set(x, 20, cz - halfZ,
                        Blocks.STONE_BRICK_WALL.defaultBlockState());
                city.set(x, 20, cz + halfZ,
                        Blocks.STONE_BRICK_WALL.defaultBlockState());
            }
        }
        addGateCrest(city, cx, cz);
    }

    private static void addGateCrest(Builder city, int cx, int cz) {
        Block background = Blocks.WOOL.blue();
        Block foreground = Blocks.WOOL.yellow();
        int halfWidth = CREST_910[0].length() / 2;
        if (cz != 0) {
            int innerZ = cz > 0 ? cz - 4 : cz + 4;
            int outerZ = cz > 0 ? cz + 4 : cz - 4;
            city.fill(cx - halfWidth - 2, cx + halfWidth + 2, 10, 20,
                    innerZ, innerZ, Blocks.DEEPSLATE_TILES.defaultBlockState());
            city.fill(cx - halfWidth - 1, cx + halfWidth + 1, 11, 19,
                    innerZ, innerZ, background.defaultBlockState());
            placeCrest(city, cx - halfWidth, innerZ, 12, true,
                    background, foreground, cz > 0);
            city.fill(cx - halfWidth - 2, cx + halfWidth + 2, 10, 20,
                    outerZ, outerZ, Blocks.DEEPSLATE_TILES.defaultBlockState());
            city.fill(cx - halfWidth - 1, cx + halfWidth + 1, 11, 19,
                    outerZ, outerZ, background.defaultBlockState());
            placeCrest(city, cx - halfWidth, outerZ, 12, true,
                    background, foreground, cz <= 0);
        } else {
            int innerX = cx > 0 ? cx - 4 : cx + 4;
            int outerX = cx > 0 ? cx + 4 : cx - 4;
            city.fill(innerX, innerX, 10, 20,
                    cz - halfWidth - 2, cz + halfWidth + 2,
                    Blocks.DEEPSLATE_TILES.defaultBlockState());
            city.fill(innerX, innerX, 11, 19,
                    cz - halfWidth - 1, cz + halfWidth + 1,
                    background.defaultBlockState());
            placeCrest(city, innerX, cz - halfWidth, 12, false,
                    background, foreground, false);
            city.fill(outerX, outerX, 10, 20,
                    cz - halfWidth - 2, cz + halfWidth + 2,
                    Blocks.DEEPSLATE_TILES.defaultBlockState());
            city.fill(outerX, outerX, 11, 19,
                    cz - halfWidth - 1, cz + halfWidth + 1,
                    background.defaultBlockState());
            placeCrest(city, outerX, cz - halfWidth, 12, false,
                    background, foreground, cx > 0);
        }
    }

    private static BlockState wallBlock(int a, int b) {
        int value = Math.floorMod(a * 17 + b * 31, 19);
        if (value == 0) {
            return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        }
        if (value == 1) {
            return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        }
        if (value == 2) {
            return Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
        }
        if (value == 3) {
            return Blocks.DEEPSLATE_TILES.defaultBlockState();
        }
        if (value == 4) {
            return Blocks.POLISHED_ANDESITE.defaultBlockState();
        }
        return Blocks.STONE_BRICKS.defaultBlockState();
    }

    private static void buildAdaptiveMoatAndBridges(Builder city) {
        for (int x = -86; x <= 86; x++) {
            for (int z = -86; z <= 86; z++) {
                int ax = Math.abs(x);
                int az = Math.abs(z);
                int wobble = pathHash(x / 2, z / 2, 910);
                int inner = 77 + (wobble < 25 ? 1 : 0);
                int outer = 81 + (wobble > 78 ? 1 : 0);
                boolean xChannel = ax >= inner && ax <= outer && az <= 84;
                boolean zChannel = az >= inner && az <= outer && ax <= 84;
                if (!xChannel && !zChannel) {
                    if ((ax >= 75 && ax <= 84 && az <= 86)
                            || (az >= 75 && az <= 84 && ax <= 86)) {
                        city.clearGround(x, x, 1, 3, z, z);
                        city.setGround(x, 0, z, bankBlock(x, z));
                    }
                    continue;
                }
                city.clearGround(x, x, -1, 8, z, z);
                city.setGround(x, -4, z,
                        wobble < 30
                                ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                                : Blocks.COBBLESTONE.defaultBlockState());
                city.setGround(x, -3, z, Blocks.WATER.defaultBlockState());
                city.setGround(x, -2, z, Blocks.WATER.defaultBlockState());
                city.setGround(x, -1, z, Blocks.WATER.defaultBlockState());
                if (wobble > 88) {
                    city.setGround(x, 0, z,
                            wobble > 94
                                    ? Blocks.SEAGRASS.defaultBlockState()
                                    : Blocks.GRAVEL.defaultBlockState());
                }
            }
        }
        paveRoad(city, -7, 7, -88, -74);
        paveRoad(city, -7, 7, 74, 88);
        paveRoad(city, -88, -74, -7, 7);
        paveRoad(city, 74, 88, -7, 7);
        for (int[] gate : new int[][]{{0, -1}, {0, 1}, {-1, 0}, {1, 0}}) {
            if (gate[0] == 0) {
                int z1 = Math.min(74 * gate[1], 87 * gate[1]);
                int z2 = Math.max(74 * gate[1], 87 * gate[1]);
                city.useGroundAt(-7, 7, z1, z2);
                city.fill(-7, 7, 0, 0, z1, z2,
                        Blocks.SPRUCE_PLANKS.defaultBlockState());
                for (int z = z1; z <= z2; z++) {
                    city.set(-7, 1, z, Blocks.DARK_OAK_FENCE.defaultBlockState());
                    city.set(7, 1, z, Blocks.DARK_OAK_FENCE.defaultBlockState());
                }
            } else {
                int x1 = Math.min(74 * gate[0], 87 * gate[0]);
                int x2 = Math.max(74 * gate[0], 87 * gate[0]);
                city.useGroundAt(x1, x2, -7, 7);
                for (int x = x1; x <= x2; x++) {
                    for (int z = -7; z <= 7; z++) {
                        int hash = pathHash(x, z, 701);
                        city.set(
                                x,
                                0,
                                z,
                                hash < 45
                                        ? Blocks.GRAVEL.defaultBlockState()
                                        : hash < 75
                                        ? Blocks.COBBLESTONE.defaultBlockState()
                                        : Blocks.COARSE_DIRT.defaultBlockState()
                        );
                    }
                }
            }
        }
    }

    private static BlockState bankBlock(int x, int z) {
        int hash = pathHash(x, z, 811);
        if (hash < 30) return Blocks.COARSE_DIRT.defaultBlockState();
        if (hash < 52) return Blocks.GRAVEL.defaultBlockState();
        if (hash < 72) return Blocks.COBBLESTONE.defaultBlockState();
        if (hash < 88) return Blocks.GRASS_BLOCK.defaultBlockState();
        return Blocks.MOSS_BLOCK.defaultBlockState();
    }

    private static void buildMoatAndBridges(Builder city) {
        for (int x = -86; x <= 86; x++) {
            for (int z = -86; z <= 86; z++) {
                int ax = Math.abs(x);
                int az = Math.abs(z);
                boolean xChannel = ax >= 77 && ax <= 82 && az <= 84;
                boolean zChannel = az >= 77 && az <= 82 && ax <= 84;
                if (!xChannel && !zChannel) {
                    continue;
                }
                city.clear(x, x, -1, 10, z, z);
                city.set(x, -5, z, Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                city.set(x, -4, z, Blocks.WATER.defaultBlockState());
                city.set(x, -3, z, Blocks.WATER.defaultBlockState());
                city.set(x, -2, z, Blocks.WATER.defaultBlockState());
                city.set(x, -1, z, Blocks.WATER.defaultBlockState());
            }
        }
        for (int edge : new int[]{-86, -76, 76, 86}) {
            for (int coordinate = -86; coordinate <= 86; coordinate++) {
                city.fill(coordinate, coordinate, -1, 0, edge, edge,
                        Blocks.STONE_BRICKS.defaultBlockState());
                city.fill(edge, edge, -1, 0, coordinate, coordinate,
                        Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        paveRoad(city, -7, 7, -88, -74);
        paveRoad(city, -7, 7, 74, 88);
        paveRoad(city, -88, -74, -7, 7);
        paveRoad(city, 74, 88, -7, 7);
        for (int[] gate : new int[][]{{0, -1}, {0, 1}, {-1, 0}, {1, 0}}) {
            boolean northSouth = gate[0] == 0;
            if (northSouth) {
                int end = gate[1] * 87;
                city.fill(-7, 7, 0, 0, Math.min(gate[1] * 74, end),
                        Math.max(gate[1] * 74, end),
                        Blocks.SPRUCE_PLANKS.defaultBlockState());
                for (int z = Math.min(74, Math.abs(end)) * gate[1];
                     Math.abs(z) <= 86;
                     z += gate[1]) {
                    city.set(-7, 1, z, Blocks.DARK_OAK_FENCE.defaultBlockState());
                    city.set(7, 1, z, Blocks.DARK_OAK_FENCE.defaultBlockState());
                }
            } else {
                int end = gate[0] * 87;
                city.fill(Math.min(gate[0] * 74, end),
                        Math.max(gate[0] * 74, end), 0, 0, -7, 7,
                        Blocks.SPRUCE_PLANKS.defaultBlockState());
                for (int x = Math.min(74, Math.abs(end)) * gate[0];
                     Math.abs(x) <= 86;
                     x += gate[0]) {
                    city.set(x, 1, -7, Blocks.DARK_OAK_FENCE.defaultBlockState());
                    city.set(x, 1, 7, Blocks.DARK_OAK_FENCE.defaultBlockState());
                }
            }
        }
    }

    private static void buildCrestAndSkyline(Builder city) {
        for (int[] pos : new int[][]{
                {-60, -60}, {60, -60}, {-60, 60}, {60, 60}
        }) {
            city.setGround(pos[0], 1, pos[1], Blocks.WOOL.blue().defaultBlockState());
            city.setGround(pos[0], 2, pos[1], Blocks.WOOL.yellow().defaultBlockState());
            city.setGround(pos[0], 3, pos[1], Blocks.LANTERN.defaultBlockState());
        }
    }

    private static void buildStructuredLandscaping(Builder city, RandomSource random) {
        for (int[] center : new int[][]{
                {-29, -29}, {29, -29}, {-29, 29}, {29, 29}
        }) {
            int cx = center[0];
            int cz = center[1];
            if (!city.canReserve(cx - 4, cx + 4, cz - 4, cz + 4)) {
                continue;
            }
            city.reserve(cx - 4, cx + 4, cz - 4, cz + 4);
            city.clear(cx - 4, cx + 4, 1, 7, cz - 4, cz + 4);
            for (int x = cx - 3; x <= cx + 3; x++) {
                for (int z = cz - 3; z <= cz + 3; z++) {
                    city.set(x, 0, z, Blocks.GRASS_BLOCK.defaultBlockState());
                    boolean edge = Math.abs(x - cx) == 3 || Math.abs(z - cz) == 3;
                    if (edge && Math.floorMod(x * 5 + z * 7, 3) == 0) {
                        city.set(x, 1, z, flower(random).defaultBlockState());
                    }
                }
            }
            city.set(cx, 1, cz, Blocks.DARK_OAK_FENCE.defaultBlockState());
            city.set(cx, 2, cz, Blocks.LANTERN.defaultBlockState());
            city.set(cx - 2, 1, cz + 2,
                    Blocks.DARK_OAK_STAIRS.defaultBlockState()
                            .setValue(StairBlock.FACING, Direction.EAST));
            city.set(cx + 2, 1, cz - 2,
                    Blocks.DARK_OAK_STAIRS.defaultBlockState()
                            .setValue(StairBlock.FACING, Direction.WEST));
        }
    }

    private static Block flower(RandomSource random) {
        return switch (random.nextInt(6)) {
            case 0 -> Blocks.POPPY;
            case 1 -> Blocks.DANDELION;
            case 2 -> Blocks.AZURE_BLUET;
            case 3 -> Blocks.CORNFLOWER;
            case 4 -> Blocks.OXEYE_DAISY;
            default -> Blocks.ALLIUM;
        };
    }

    private static void buildGardensAndStreetDetails(Builder city, RandomSource random) {
        int[][] gardens = {
                {-46, 22}, {46, -22}, {-46, -22}, {46, 22},
                {-48, 12}, {48, -12}
        };
        for (int index = 0; index < gardens.length; index++) {
            int[] garden = gardens[index];
            int cx = garden[0];
            int cz = garden[1];
            if (!city.canReserve(cx - 4, cx + 4, cz - 3, cz + 4)) {
                continue;
            }
            city.reserve(cx - 4, cx + 4, cz - 3, cz + 4);
            city.clearGround(cx - 3, cx + 3, 1, 4, cz - 2, cz + 2);
            city.fillGround(cx - 3, cx + 3, 0, 0, cz - 2, cz + 2,
                    Blocks.GRASS_BLOCK.defaultBlockState());
            city.fillGround(cx - 3, cx + 3, 1, 1, cz - 2, cz - 2,
                    Blocks.STONE_BRICK_WALL.defaultBlockState());
            city.fillGround(cx - 3, cx + 3, 1, 1, cz + 2, cz + 2,
                    Blocks.STONE_BRICK_WALL.defaultBlockState());
            if (index % 2 == 0) {
                buildSmallTree(city, cx, cz, random.nextBoolean());
            } else {
                city.setGround(cx - 1, 1, cz,
                        Blocks.AZALEA_LEAVES.defaultBlockState());
                city.setGround(cx + 1, 1, cz,
                        Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState());
                city.setGround(cx, 1, cz - 1, Blocks.POPPY.defaultBlockState());
                city.setGround(cx, 1, cz + 1, Blocks.DANDELION.defaultBlockState());
            }
            city.setGround(cx, 2, cz + 3, Blocks.LANTERN.defaultBlockState());
            city.setGround(cx, 1, cz + 3, Blocks.STONE_BRICK_WALL.defaultBlockState());
        }
        for (int coordinate = -60; coordinate <= 60; coordinate += 12) {
            if (Math.abs(coordinate) > 8) {
                city.setGround(coordinate, 1, -33, Blocks.STONE_BRICK_WALL.defaultBlockState());
                city.setGround(coordinate, 2, -33, Blocks.LANTERN.defaultBlockState());
                city.setGround(coordinate, 1, 33, Blocks.STONE_BRICK_WALL.defaultBlockState());
                city.setGround(coordinate, 2, 33, Blocks.LANTERN.defaultBlockState());
                city.setGround(-33, 1, coordinate, Blocks.STONE_BRICK_WALL.defaultBlockState());
                city.setGround(-33, 2, coordinate, Blocks.LANTERN.defaultBlockState());
                city.setGround(33, 1, coordinate, Blocks.STONE_BRICK_WALL.defaultBlockState());
                city.setGround(33, 2, coordinate, Blocks.LANTERN.defaultBlockState());
            }
        }
    }

    private static void fillVacantLots(Builder city, RandomSource random) {
        for (int x = -64; x <= 64; x += 7) {
            for (int z = -64; z <= 64; z += 7) {
                if (Math.abs(x) < 10 && Math.abs(z) < 10) {
                    continue;
                }
                if (!city.canReserve(x - 2, x + 2, z - 2, z + 2)) {
                    continue;
                }
                int hash = pathHash(x, z, 1901);
                if (hash > 58) {
                    continue;
                }
                city.reserve(x - 2, x + 2, z - 2, z + 2);
                city.clearGround(x - 2, x + 2, 1, 5, z - 2, z + 2);
                switch (Math.floorMod(hash, 5)) {
                    case 0 -> {
                        for (int dx = -2; dx <= 2; dx++) {
                            for (int dz = -2; dz <= 2; dz++) {
                                if (pathHash(x + dx, z + dz, 707) < 78) {
                                    city.setGround(x + dx, 0, z + dz,
                                            Blocks.GRASS_BLOCK.defaultBlockState());
                                    city.setGround(x + dx, 1, z + dz,
                                            pathHash(x + dx, z + dz, 809) < 28
                                                    ? Blocks.SHORT_GRASS.defaultBlockState()
                                                    : Blocks.TALL_GRASS.defaultBlockState());
                                }
                            }
                        }
                    }
                    case 1 -> buildVegetableGarden(city, x, z);
                    case 2 -> {
                        city.setGround(x - 1, 0, z, Blocks.COARSE_DIRT.defaultBlockState());
                        city.setGround(x - 1, 1, z, Blocks.HAY_BLOCK.defaultBlockState());
                        city.setGround(x, 0, z, Blocks.COARSE_DIRT.defaultBlockState());
                        city.setGround(x, 1, z, Blocks.BARREL.defaultBlockState());
                        city.setGround(x + 1, 0, z, Blocks.COARSE_DIRT.defaultBlockState());
                        city.setGround(x + 1, 1, z, Blocks.CHEST.defaultBlockState());
                    }
                    case 3 -> {
                        city.setGround(x, 0, z, Blocks.GRASS_BLOCK.defaultBlockState());
                        buildSmallTree(city, x, z, pathHash(x, z, 313) % 2 == 0);
                        for (int index = 0; index < 5; index++) {
                            city.setGround(
                                    x + random.nextInt(5) - 2,
                                    1,
                                    z + random.nextInt(5) - 2,
                                    Blocks.OAK_LEAVES.defaultBlockState()
                            );
                        }
                    }
                    default -> {
                        city.fillGround(x - 1, x + 1, 0, 0, z - 1, z + 1,
                                Blocks.COBBLESTONE.defaultBlockState());
                        city.setGround(x, -1, z, Blocks.WATER.defaultBlockState());
                        city.setGround(x - 1, 1, z - 1, Blocks.STONE_BRICK_WALL.defaultBlockState());
                        city.setGround(x + 1, 1, z - 1, Blocks.STONE_BRICK_WALL.defaultBlockState());
                        city.setGround(x - 1, 1, z + 1, Blocks.STONE_BRICK_WALL.defaultBlockState());
                        city.setGround(x + 1, 1, z + 1, Blocks.STONE_BRICK_WALL.defaultBlockState());
                        city.setGround(x, 1, z, Blocks.OAK_FENCE.defaultBlockState());
                        city.setGround(x, 2, z, Blocks.LANTERN.defaultBlockState());
                    }
                }
            }
        }
    }

    private static void buildVegetableGarden(Builder city, int cx, int cz) {
        city.fillGround(cx - 2, cx + 2, 0, 0, cz - 2, cz + 2,
                Blocks.GRASS_BLOCK.defaultBlockState());
        for (int x = cx - 2; x <= cx + 2; x++) {
            city.setGround(x, 1, cz - 2, Blocks.OAK_FENCE.defaultBlockState());
            city.setGround(x, 1, cz + 2, Blocks.OAK_FENCE.defaultBlockState());
        }
        for (int z = cz - 2; z <= cz + 2; z++) {
            city.setGround(cx - 2, 1, z, Blocks.OAK_FENCE.defaultBlockState());
            city.setGround(cx + 2, 1, z, Blocks.OAK_FENCE.defaultBlockState());
        }
        for (int x = cx - 1; x <= cx + 1; x++) {
            city.setGround(x, 0, cz - 1, Blocks.FARMLAND.defaultBlockState());
            city.setGround(x, 0, cz + 1, Blocks.FARMLAND.defaultBlockState());
            city.setGround(x, 1, cz - 1,
                    Math.floorMod(x, 2) == 0
                            ? Blocks.WHEAT.defaultBlockState()
                            : Blocks.CARROTS.defaultBlockState());
            city.setGround(x, 1, cz + 1,
                    Math.floorMod(x, 2) == 0
                            ? Blocks.BEETROOTS.defaultBlockState()
                            : Blocks.POTATOES.defaultBlockState());
        }
        city.setGround(cx, 1, cz, Blocks.WATER.defaultBlockState());
    }

    private static void buildSmallTree(Builder city, int cx, int cz, boolean cherry) {
        city.fillGround(cx, cx, 1, 4, cz, cz, Blocks.OAK_LOG.defaultBlockState());
        Block leaves = cherry ? Blocks.CHERRY_LEAVES : Blocks.OAK_LEAVES;
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                int distance = Math.abs(x) + Math.abs(z);
                if (distance <= 3) {
                    city.setGround(cx + x, 4, cz + z, leaves.defaultBlockState());
                    city.setGround(cx + x, 5, cz + z, leaves.defaultBlockState());
                }
            }
        }
        city.setGround(cx, 6, cz, leaves.defaultBlockState());
    }

    private static void placeFacadeBanner(
            Builder city,
            int cx,
            int cz,
            int halfX,
            int halfZ,
            Direction facing,
            int y
    ) {
        if (facing.getAxis() == Direction.Axis.X) {
            int x = facing == Direction.EAST ? cx + halfX + 1 : cx - halfX - 1;
            city.set(x, y, cz, ModBlocks.MARKET_BANNER.get().defaultBlockState());
        } else {
            int z = facing == Direction.SOUTH ? cz + halfZ + 1 : cz - halfZ - 1;
            city.set(cx, y, z, ModBlocks.MARKET_BANNER.get().defaultBlockState());
        }
    }

    private static void placeBed(
            Builder city,
            int x,
            int z,
            int facingValue,
            Direction facing
    ) {
        Direction bedFacing = facing.getAxis() == Direction.Axis.X
                ? (facing == Direction.EAST ? Direction.WEST : Direction.EAST)
                : (facing == Direction.SOUTH ? Direction.NORTH : Direction.SOUTH);
        city.set(x, 1, z, Blocks.BED.red().defaultBlockState()
                .setValue(BedBlock.FACING, bedFacing)
                .setValue(BedBlock.PART, BedPart.FOOT));
        BlockPos headOffset = switch (bedFacing) {
            case SOUTH -> new BlockPos(0, 0, 1);
            case WEST -> new BlockPos(-1, 0, 0);
            case EAST -> new BlockPos(1, 0, 0);
            default -> new BlockPos(0, 0, -1);
        };
        city.set(x + headOffset.getX(), 1, z + headOffset.getZ(),
                Blocks.BED.red().defaultBlockState()
                        .setValue(BedBlock.FACING, bedFacing)
                        .setValue(BedBlock.PART, BedPart.HEAD));
    }

    private static Direction facingTowardCenter(int x, int z) {
        if (Math.abs(x) >= Math.abs(z)) {
            return x < 0 ? Direction.EAST : Direction.WEST;
        }
        return z < 0 ? Direction.SOUTH : Direction.NORTH;
    }

    private static void placeCrest(
            Builder city,
            int startX,
            int startZ,
            int baseY,
            boolean alongX,
            Block background,
            Block foreground,
            boolean reverseColumns
    ) {
        for (int row = 0; row < CREST_910.length; row++) {
            String pattern = CREST_910[row];
            for (int column = 0; column < pattern.length(); column++) {
                int sourceColumn = reverseColumns
                        ? pattern.length() - 1 - column
                        : column;
                Block block = pattern.charAt(sourceColumn) == '1'
                        ? foreground
                        : background;
                city.set(
                        alongX ? startX + column : startX,
                        baseY + row,
                        alongX ? startZ : startZ + column,
                        block.defaultBlockState()
                );
            }
        }
    }

    private static void placeGroundCrest(
            Builder city,
            int startX,
            int startZ,
            int baseY,
            Block background,
            Block foreground
    ) {
        for (int row = 0; row < CREST_910.length; row++) {
            String pattern = CREST_910[row];
            for (int column = 0; column < pattern.length(); column++) {
                Block block = pattern.charAt(column) == '1' ? foreground : background;
                city.set(startX + column, baseY, startZ + row, block.defaultBlockState());
            }
        }
    }

    private static int[][] createHouseCenters() {
        return new int[][]{
                {-14, -45}, {14, -45}, {-45, -14}, {45, -14},
                {-14, 45}, {14, 45}, {-45, 14}, {45, 14}
        };
    }

    static List<BlockPos> bannerPositions(BlockPos floor) {
        List<BlockPos> result = new ArrayList<>();
        for (int[] stall : STALL_CENTERS) {
            result.add(floor.offset(stall[0], 1, stall[1] + 3));
        }
        for (int[] house : HOUSE_CENTERS) {
            Direction facing = facingTowardCenter(house[0], house[1]);
            result.add(bannerAtFacade(floor, house[0], house[1], facing, 5, 3));
        }
        for (int[] building : FUNCTION_CENTERS) {
            Direction facing = facingTowardCenter(building[0], building[1]);
            result.add(bannerAtFacade(floor, building[0], building[1], facing, 6, 4));
        }
        result.addAll(List.of(
                floor.offset(-10, 11, -75),
                floor.offset(10, 11, -75),
                floor.offset(-10, 11, 77),
                floor.offset(10, 11, 77)
        ));
        return result;
    }

    private static BlockPos bannerAtFacade(
            BlockPos floor,
            int cx,
            int cz,
            Direction facing,
            int distance,
            int y
    ) {
        if (facing.getAxis() == Direction.Axis.X) {
            int x = facing == Direction.EAST ? cx + distance : cx - distance;
            return floor.offset(x, y, cz);
        }
        int z = facing == Direction.SOUTH ? cz + distance : cz - distance;
        return floor.offset(cx, y, z);
    }

    static void decorateBanners(ServerLevel level, BlockPos floor) {
        for (BlockPos position : bannerPositions(floor)) {
            MarketBanners.decorate(level, position);
        }
    }

    static void populateChests(ServerLevel level, BlockPos floor) {
        for (int index = 0; index < CHEST_POSITIONS.length; index++) {
            BlockPos pos = floor.offset(
                    CHEST_POSITIONS[index][0],
                    1,
                    CHEST_POSITIONS[index][1]
            );
            if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
                chest.setComponents(DataComponentMap.builder()
                        .set(DataComponents.CUSTOM_NAME, Component.literal(
                                index == 0 ? "910 商队库存 · 甲" : "910 商队库存 · 乙"
                        ))
                        .build());
                chest.setChanged();
            }
        }
        for (int index = 0; index < FUNCTION_CENTERS.length; index++) {
            int[] center = FUNCTION_CENTERS[index];
            int[] offset = CIVIC_CHEST_OFFSETS[index];
            BlockPos pos = floor.offset(
                    center[0] + offset[0],
                    1,
                    center[1] + offset[1]
            );
            if (!(level.getBlockEntity(pos) instanceof ChestBlockEntity chest)) {
                continue;
            }
            chest.setComponents(DataComponentMap.builder()
                    .set(DataComponents.CUSTOM_NAME, Component.literal(
                            BUILDING_NAMES[index] + "物资箱"
                    ))
                    .build());
            chest.setLootTable(lootTable(BUILDING_LOOT.get(index)));
            chest.setLootTableSeed(pos.asLong() ^ (level.getGameTime() * 31L));
            chest.setChanged();
        }
        for (int index = 0; index < HOUSE_CENTERS.length; index++) {
            int[] center = HOUSE_CENTERS[index];
            int[] offset = HOUSE_CHEST_OFFSETS[index % HOUSE_CHEST_OFFSETS.length];
            BlockPos pos = floor.offset(center[0] + offset[0], 1, center[1] + offset[1]);
            if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest
                    && chest.getLootTable() == null) {
                chest.setLootTable(lootTable("chests/village/village_house"));
                chest.setLootTableSeed(pos.asLong() ^ level.getGameTime());
                chest.setChanged();
            }
        }
    }

    private static ResourceKey<LootTable> lootTable(String path) {
        return ResourceKey.create(
                net.minecraft.core.registries.Registries.LOOT_TABLE,
                net.minecraft.resources.Identifier.withDefaultNamespace(path)
        );
    }

    static List<PopulationTask> populationTasks(BlockPos floor) {
        List<PopulationTask> tasks = new ArrayList<>();
        tasks.add(new PopulationTask(
                PopulationKind.VENDOR,
                floor.offset(0, 1, 4),
                "",
                0,
                "",
                "townmarket910_population_vendor"
        ));
        for (int index = 0; index < STALL_CENTERS.length; index++) {
            int[] stall = STALL_CENTERS[index];
            tasks.add(new PopulationTask(
                    PopulationKind.STALL,
                    floor.offset(stall[0], 1, stall[1] + 2),
                    "910 摊主",
                    index,
                    "",
                    "townmarket910_population_stall_" + (index + 1)
            ));
        }
        int[][] memberOffsets = {
                {-2, -2}, {2, -2}, {-3, 2}, {3, 2}, {-1, 3}, {1, 3}
        };
        int[] familyVariants = {0, 5, 3, 6, 7, 4};
        for (int family = 0; family < HOUSE_CENTERS.length; family++) {
            int[] house = HOUSE_CENTERS[family];
            String surname = FAMILY_SURNAMES.get(family % FAMILY_SURNAMES.size());
            String[] names = {
                    MALE_NAMES.get((family * 3) % MALE_NAMES.size())
                            + " · " + surname + " · 父亲",
                    FEMALE_NAMES.get((family * 3 + 1) % FEMALE_NAMES.size())
                            + " · " + surname + " · 母亲",
                    MALE_NAMES.get((family * 3 + 2) % MALE_NAMES.size())
                            + " · " + surname + " · 祖父",
                    FEMALE_NAMES.get((family * 3 + 3) % FEMALE_NAMES.size())
                            + " · " + surname + " · 祖母",
                    (family % 2 == 0
                            ? FEMALE_NAMES.get((family * 5 + 4) % FEMALE_NAMES.size())
                            : MALE_NAMES.get((family * 5 + 4) % MALE_NAMES.size()))
                            + " · " + surname + " · 孩子",
                    MALE_NAMES.get((family * 7 + 5) % MALE_NAMES.size())
                            + " · " + surname + " · 学徒"
            };
            for (int member = 0; member < memberOffsets.length; member++) {
                int[] offset = memberOffsets[member];
                tasks.add(new PopulationTask(
                        PopulationKind.FAMILY,
                        floor.offset(
                                house[0] + offset[0],
                                1,
                                house[1] + offset[1]
                        ),
                        names[member],
                        familyVariants[member],
                        "",
                        "townmarket910_family_" + (family + 1)
                                + "_" + (member + 1)
                ));
            }
        }
        int[] specialVariants = {2, 5, 0, 4, 1, 0};
        for (int index = 0; index < FUNCTION_CENTERS.length; index++) {
            int[] building = FUNCTION_CENTERS[index];
            tasks.add(new PopulationTask(
                    PopulationKind.SPECIAL,
                    floor.offset(building[0] + 2, 1, building[1] + 1),
                    SPECIAL_NAMES.get(index),
                    specialVariants[index],
                    "",
                    "townmarket910_population_special_" + (index + 1)
            ));
        }
        List<BlockPos> guardPositions = guardPositions(floor);
        List<String> roles = guardRoles();
        for (int index = 0; index < guardPositions.size(); index++) {
            tasks.add(new PopulationTask(
                    PopulationKind.GUARD,
                    guardPositions.get(index),
                    "",
                    0,
                    roles.get(index),
                    "townmarket910_population_guard_" + (index + 1)
            ));
        }
        tasks.sort(Comparator.comparingInt(task -> switch (task.kind()) {
            case GUARD -> 0;
            case VENDOR -> 1;
            case SPECIAL -> 2;
            case STALL -> 3;
            case FAMILY -> 4;
        }));
        return tasks;
    }

    static boolean hasSpawnRoom(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty();
    }

    static BlockPos findSpawnNear(ServerLevel level, BlockPos target) {
        for (int radius = 0; radius <= 8; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    for (int dy : new int[]{1, 0, -1, 2, -2, 3, -3}) {
                        BlockPos candidate = target.offset(dx, dy, dz);
                        if (hasSpawnRoom(level, candidate)) {
                            return candidate;
                        }
                    }
                }
            }
        }
        return null;
    }

    static boolean populationTaskExists(ServerLevel level, PopulationTask task) {
        net.minecraft.world.phys.AABB near =
                new net.minecraft.world.phys.AABB(task.pos()).inflate(160.0, 64.0, 160.0);
        return switch (task.kind()) {
            case VENDOR -> !level.getEntitiesOfClass(
                    MarketVendor.class,
                    near,
                    vendor -> vendor.entityTags().contains(task.tag())
            ).isEmpty();
            case STALL -> !level.getEntitiesOfClass(
                    Villager.class,
                    near,
                    villager -> villager.entityTags().contains(task.tag())
            ).isEmpty();
            case FAMILY -> !level.getEntitiesOfClass(
                    TownResident.class,
                    near,
                    resident -> resident.entityTags().contains(task.tag())
            ).isEmpty();
            case SPECIAL -> !level.getEntitiesOfClass(
                    TownResident.class,
                    near,
                    resident -> resident.entityTags().contains(task.tag())
            ).isEmpty();
            case GUARD -> !level.getEntitiesOfClass(
                    MarketGuard.class,
                    near,
                    guard -> guard.entityTags().contains(task.tag())
            ).isEmpty();
        };
    }

    static boolean spawnPopulationTask(ServerLevel level, PopulationTask task) {
        return switch (task.kind()) {
            case VENDOR -> {
                MarketVendor vendor = VillageMarketStall.spawnConfiguredVendor(
                        level,
                        task.pos(),
                        180.0F
                );
                if (vendor == null) {
                    yield false;
                }
                vendor.addTag(task.tag());
                yield true;
            }
            case STALL -> {
                Villager vendor = net.minecraft.world.entity.EntityTypes.VILLAGER.spawn(
                        level,
                        task.pos(),
                        EntitySpawnReason.STRUCTURE
                );
                if (vendor == null) {
                    yield false;
                }
                vendor.setPersistenceRequired();
                vendor.setPermanentlyInvulnerable(true);
                vendor.setNoAi(true);
                vendor.setVillagerData(vendor.getVillagerData()
                        .withProfession(
                                level.registryAccess(),
                                STALL_PROFESSIONS.get(task.variant())
                        )
                        .withLevel(2));
                vendor.setVillagerXp(20);
                vendor.setCustomName(Component.literal("910 摊主"));
                vendor.setCustomNameVisible(false);
                vendor.addTag("townmarket910_stall_vendor");
                vendor.addTag(task.tag());
                yield true;
            }
            case FAMILY -> {
                TownResident resident = TownResident.spawn(
                        level,
                        task.pos(),
                        task.variant(),
                        task.name()
                );
                if (resident == null) {
                    yield false;
                }
                resident.addTag(task.tag());
                yield true;
            }
            case SPECIAL -> {
                TownResident resident = TownResident.spawnSpecial(
                        level,
                        task.pos(),
                        task.variant(),
                        task.name()
                );
                if (resident == null) {
                    yield false;
                }
                resident.addTag(task.tag());
                yield true;
            }
            case GUARD -> {
                MarketGuard guard = MarketGuard.spawn(
                        level,
                        task.pos(),
                        guardFacing(task.role()),
                        task.role()
                );
                if (guard == null) {
                    yield false;
                }
                guard.addTag(task.tag());
                yield true;
            }
        };
    }

    private static float guardFacing(String role) {
        if (role.contains("北门")) return 180.0F;
        if (role.contains("西门")) return 90.0F;
        if (role.contains("东门")) return -90.0F;
        return 0.0F;
    }

    private static List<BlockPos> guardPositions(BlockPos floor) {
        List<BlockPos> positions = new ArrayList<>();
        for (int z : new int[]{-WALL_EDGE, WALL_EDGE}) {
            for (int x : new int[]{-45, -15, 15, 45}) {
                positions.add(floor.offset(x, 8, z));
            }
        }
        for (int x : new int[]{-WALL_EDGE, WALL_EDGE}) {
            for (int z : new int[]{-45, -15, 15, 45}) {
                positions.add(floor.offset(x, 8, z));
            }
        }
        positions.addAll(List.of(
                floor.offset(0, 1, -54),
                floor.offset(0, 1, 54),
                floor.offset(-54, 1, 0),
                floor.offset(54, 1, 0),
                floor.offset(-18, 1, -18),
                floor.offset(18, 1, -18),
                floor.offset(-18, 1, 18),
                floor.offset(18, 1, 18),
                floor.offset(-34, 1, 28),
                floor.offset(34, 1, 28),
                floor.offset(-34, 1, -28),
                floor.offset(34, 1, -28),
                floor.offset(-48, 1, 0),
                floor.offset(48, 1, 0),
                floor.offset(0, 1, -48),
                floor.offset(0, 1, 48)
        ));
        return positions;
    }

    private static List<String> guardRoles() {
        List<String> roles = new ArrayList<>();
        for (int side = 0; side < 4; side++) {
            for (int guard = 0; guard < 4; guard++) {
                roles.add("城墙巡逻");
            }
        }
        roles.addAll(List.of(
                "北门卫兵", "南门卫兵", "西门卫兵", "东门卫兵",
                "中央市场守卫", "中央市场守卫",
                "中央市场守卫", "中央市场守卫",
                "内城巡逻", "内城巡逻", "内城巡逻", "内城巡逻",
                "外环巡逻", "外环巡逻", "主干道站岗", "主干道站岗"
        ));
        return roles;
    }

    private static HouseTemplate house(
            String id,
            int halfX,
            int halfZ,
            int height,
            Block wall,
            Block roof,
            int dormers,
            boolean balcony,
            boolean tower,
            boolean chimney,
            boolean hipRoof
    ) {
        return new HouseTemplate(
                id,
                halfX,
                halfZ,
                height,
                wall,
                roof,
                dormers,
                balcony,
                tower,
                chimney,
                hipRoof
        );
    }

    private static Identifier templateId(String path) {
        return Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, path);
    }

    private record HouseTemplate(
            String id,
            int halfX,
            int halfZ,
            int height,
            Block wall,
            Block roof,
            int dormers,
            boolean balcony,
            boolean tower,
            boolean chimney,
            boolean hipRoof
    ) {
    }

    private enum PathStyle {
        MARKET,
        MAIN,
        ALLEY
    }

    enum PopulationKind {
        VENDOR,
        STALL,
        FAMILY,
        SPECIAL,
        GUARD
    }

    record PopulationTask(
            PopulationKind kind,
            BlockPos pos,
            String name,
            int variant,
            String role,
            String tag
    ) {
    }

    @FunctionalInterface
    interface Setter {
        void set(BlockPos pos, BlockState state);
    }

    @FunctionalInterface
    interface HeightSampler {
        int surfaceY(int x, int z);
    }

    interface TemplatePlacer {
        Vec3i size(Identifier id);

        boolean place(
                Identifier id,
                BlockPos origin,
                Rotation rotation,
                BoundingBox chunkBounds,
                RandomSource random
        );
    }

    private static final class Builder {
        private final BlockPos floor;
        private final Setter setter;
        private final BoundingBox bounds;
        private final HeightSampler heightSampler;
        private final TemplatePlacer templatePlacer;
        private final boolean[][] reserved = new boolean[185][185];
        private boolean flatSite;
        private int elevation;

        private Builder(
                BlockPos floor,
                Setter setter,
                BoundingBox bounds,
                HeightSampler heightSampler,
                TemplatePlacer templatePlacer
        ) {
            this.floor = floor;
            this.setter = setter;
            this.bounds = bounds;
            this.heightSampler = heightSampler;
            this.templatePlacer = templatePlacer;
        }

        private void set(int x, int y, int z, BlockState state) {
            BlockPos pos = floor.offset(x, elevation + y, z);
            if (bounds.isInside(pos)) {
                setter.set(pos, state);
            }
        }

        private void setAtLevel(int x, int y, int z, BlockState state) {
            BlockPos pos = floor.offset(x, y, z);
            if (bounds.isInside(pos)) {
                setter.set(pos, state);
            }
        }

        private void fill(
                int x1,
                int x2,
                int y1,
                int y2,
                int z1,
                int z2,
                BlockState state
        ) {
            BlockPos min = floor.offset(x1, elevation + y1, z1);
            BlockPos max = floor.offset(x2, elevation + y2, z2);
            int minX = Math.max(Math.min(min.getX(), max.getX()), bounds.minX());
            int maxX = Math.min(Math.max(min.getX(), max.getX()), bounds.maxX());
            int minY = Math.max(Math.min(min.getY(), max.getY()), bounds.minY());
            int maxY = Math.min(Math.max(min.getY(), max.getY()), bounds.maxY());
            int minZ = Math.max(Math.min(min.getZ(), max.getZ()), bounds.minZ());
            int maxZ = Math.min(Math.max(min.getZ(), max.getZ()), bounds.maxZ());
            for (int y = minY; y <= maxY; y++) {
                for (int x = minX; x <= maxX; x++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        setter.set(new BlockPos(x, y, z), state);
                    }
                }
            }
        }

        private void clear(int x1, int x2, int y1, int y2, int z1, int z2) {
            fill(x1, x2, y1, y2, z1, z2, Blocks.AIR.defaultBlockState());
        }

        private int groundAt(int x, int z) {
            if (flatSite) {
                return 0;
            }
            int surface = heightSampler.surfaceY(
                    floor.getX() + x,
                    floor.getZ() + z
            ) - floor.getY();
            return Math.max(-5, Math.min(5, surface));
        }

        private int sampleGround(int x1, int x2, int z1, int z2) {
            int cx = (x1 + x2) / 2;
            int cz = (z1 + z2) / 2;
            int[] samples = {
                    groundAt(cx, cz),
                    groundAt(x1, z1),
                    groundAt(x2, z1),
                    groundAt(x1, z2),
                    groundAt(x2, z2)
            };
            java.util.Arrays.sort(samples);
            return samples[2];
        }

        private void useGroundAt(int x1, int x2, int z1, int z2) {
            elevation = sampleGround(x1, x2, z1, z2);
        }

        private void resetElevation() {
            elevation = 0;
        }

        private void setGround(int x, int y, int z, BlockState state) {
            BlockPos pos = floor.offset(x, groundAt(x, z) + y, z);
            if (bounds.isInside(pos)) {
                setter.set(pos, state);
            }
        }

        private void fillGround(
                int x1,
                int x2,
                int y1,
                int y2,
                int z1,
                int z2,
                BlockState state
        ) {
            for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                    for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
                        setGround(x, y, z, state);
                    }
                }
            }
        }

        private void clearGround(int x1, int x2, int y1, int y2, int z1, int z2) {
            fillGround(x1, x2, y1, y2, z1, z2, Blocks.AIR.defaultBlockState());
        }

        private void pad(
                int x1,
                int x2,
                int z1,
                int z2,
                BlockState foundation
        ) {
            for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                    int ground = groundAt(x, z);
                    for (int y = Math.min(ground - 3, elevation - 1);
                         y <= elevation;
                         y++) {
                        setAtLevel(x, y, z, foundation);
                    }
                }
            }
        }

        private void padCircle(int radius, BlockState foundation) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x * x + z * z > radius * radius) {
                        continue;
                    }
                    int ground = groundAt(x, z);
                    for (int y = Math.min(ground - 3, elevation - 1);
                         y <= elevation;
                         y++) {
                        setAtLevel(x, y, z, foundation);
                    }
                }
            }
        }

        private boolean canReserve(int x1, int x2, int z1, int z2) {
            for (int x = Math.max(-92, Math.min(x1, x2));
                 x <= Math.min(92, Math.max(x1, x2));
                 x++) {
                for (int z = Math.max(-92, Math.min(z1, z2));
                     z <= Math.min(92, Math.max(z1, z2));
                     z++) {
                    if (reserved[x + 92][z + 92]) {
                        return false;
                    }
                }
            }
            return true;
        }

        private void reserve(int x1, int x2, int z1, int z2) {
            for (int x = Math.max(-92, Math.min(x1, x2));
                 x <= Math.min(92, Math.max(x1, x2));
                 x++) {
                for (int z = Math.max(-92, Math.min(z1, z2));
                     z <= Math.min(92, Math.max(z1, z2));
                     z++) {
                    reserved[x + 92][z + 92] = true;
                }
            }
        }

        private int maxGround(int x1, int x2, int z1, int z2) {
            int result = Integer.MIN_VALUE;
            for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                    result = Math.max(result, groundAt(x, z));
                }
            }
            return result;
        }

        private void prepareFootprint(
                int x1,
                int x2,
                int z1,
                int z2,
                int top,
                int clearHeight
        ) {
            for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                    int ground = groundAt(x, z);
                    for (int y = ground + 1; y <= top + clearHeight; y++) {
                        setAtLevel(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                    for (int y = ground - 2; y < top; y++) {
                        boolean corner = (x == x1 || x == x2) && (z == z1 || z == z2);
                        setAtLevel(x, y, z,
                                corner
                                        ? Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState()
                                        : Math.floorMod(x * 13 + z * 7 + y, 5) == 0
                                        ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                                        : Blocks.COBBLESTONE.defaultBlockState());
                    }
                }
            }
        }
    }
}
