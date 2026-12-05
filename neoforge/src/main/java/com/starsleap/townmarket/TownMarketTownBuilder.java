package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.level.levelgen.structure.BoundingBox;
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
    static final int CITY_EDGE = 72;
    static final int WALL_EDGE = 74;
    static final int MOAT_OUTER = 82;
    static final int CITY_CLEAR_RADIUS = 88;

    private static final int[][] STALL_CENTERS = {
            {-24, -18}, {-8, -20}, {8, -20}, {24, -18},
            {-26, 0}, {26, 0},
            {-24, 18}, {-8, 20}, {8, 20}, {24, 18}
    };
    private static final int[][] FUNCTION_CENTERS = {
            {-38, -40}, {38, -40}, {-38, 40}, {38, 40},
            {-20, 44}, {20, 44}
    };
    private static final int[][] HOUSE_CENTERS = createHouseCenters();
    private static final int[][] CHEST_POSITIONS = {{-6, 7}, {6, 7}};
    private static final int[][] HOUSE_CHEST_OFFSETS = {{-2, -1}, {2, -1}};
    private static final int[][] CIVIC_CHEST_OFFSETS = {
            {2, -2}, {-4, 3}, {3, 2}, {0, 4}, {3, 2}, {4, 2}
    };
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
            BoundingBox chunkBounds
    ) {
        Builder city = new Builder(floor, setter, chunkBounds);
        buildBase(city);
        buildRoadNetwork(city);
        buildGrandMarket(city, random);
        buildCivicDistrict(city, random);
        buildResidentialDistrict(city, random);
        buildFortifications(city);
        buildMoatAndBridges(city);
        buildCrestAndSkyline(city);
        buildGardensAndStreetDetails(city, random);
        return floor.offset(0, 1, -10);
    }

    private static void buildBase(Builder city) {
        city.fill(
                -CITY_EDGE, CITY_EDGE,
                -5, 0,
                -CITY_EDGE, CITY_EDGE,
                Blocks.DEEPSLATE_TILES.defaultBlockState()
        );
        city.fill(
                -CITY_EDGE, CITY_EDGE,
                0, 0,
                -CITY_EDGE, CITY_EDGE,
                Blocks.POLISHED_ANDESITE.defaultBlockState()
        );
        // Fill the structural edge and outer bank so the city never hangs over
        // naturally generated water or caves.
        city.fill(
                -WALL_EDGE, WALL_EDGE,
                -5, 0,
                -WALL_EDGE, WALL_EDGE,
                Blocks.STONE_BRICKS.defaultBlockState()
        );
    }

    private static void buildRoadNetwork(Builder city) {
        // Cardinal avenues are intentionally wider than the old five-block
        // promenade, leaving room for carts, market traffic and lighting.
        paveRoad(city, -6, 6, -70, 70);
        paveRoad(city, -70, 70, -6, 6);
        paveRoad(city, -31, -27, -68, 68);
        paveRoad(city, 27, 31, -68, 68);
        paveRoad(city, -68, 68, -31, -27);
        paveRoad(city, -68, 68, 27, 31);
        paveRoad(city, -55, -51, -68, 68);
        paveRoad(city, 51, 55, -68, 68);
        paveRoad(city, -68, 68, -55, -51);
        paveRoad(city, -68, 68, 51, 55);
        paveRoad(city, -70, 70, -70, -67);
        paveRoad(city, -70, 70, 67, 70);
        paveRoad(city, -70, -67, -70, 70);
        paveRoad(city, 67, 70, -70, 70);

        for (int x = -28; x <= 28; x++) {
            for (int z = -28; z <= 28; z++) {
                if (x * x + z * z > 29 * 29) {
                    continue;
                }
                BlockState paving = Math.floorMod(x * 17 + z * 31, 13) == 0
                        ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState()
                        : Math.floorMod(x * 11 + z * 7, 9) == 0
                        ? Blocks.POLISHED_BLACKSTONE.defaultBlockState()
                        : Blocks.STONE_BRICKS.defaultBlockState();
                city.set(x, 0, z, paving);
            }
        }

        for (int radius : new int[]{29, 56}) {
            for (int angle = 0; angle < 360; angle += 5) {
                double radians = Math.toRadians(angle);
                int x = (int) Math.round(Math.cos(radians) * radius);
                int z = (int) Math.round(Math.sin(radians) * radius);
                city.set(x, 0, z, Blocks.POLISHED_ANDESITE.defaultBlockState());
                if (Math.floorMod(angle, 20) == 0) {
                    city.set(x, 1, z, Blocks.STONE_BRICK_WALL.defaultBlockState());
                    city.set(x, 2, z, Blocks.LANTERN.defaultBlockState());
                }
            }
        }
    }

    private static void paveRoad(Builder city, int x1, int x2, int z1, int z2) {
        city.clear(x1, x2, 1, 5, z1, z2);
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
                city.set(x, 0, z, paving);
            }
        }
    }

    private static void buildGrandMarket(Builder city, RandomSource random) {
        int cx = 0;
        int cz = 0;
        int x1 = -12;
        int x2 = 12;
        int z1 = -9;
        int z2 = 9;
        city.clear(x1 - 2, x2 + 2, 1, 24, z1 - 2, z2 + 2);
        city.fill(x1, x2, 0, 0, z1, z2, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        city.fill(x1 + 1, x2 - 1, 0, 0, z1 + 1, z2 - 1,
                Blocks.DARK_OAK_PLANKS.defaultBlockState());

        for (int x : new int[]{x1, -6, 0, 6, x2}) {
            for (int z : new int[]{z1, z2}) {
                city.fill(x, x, 1, 8, z, z, Blocks.DARK_OAK_LOG.defaultBlockState());
                city.set(x, 9, z, Blocks.LANTERN.defaultBlockState());
            }
        }
        for (int z : new int[]{z1, 0, z2}) {
            for (int x : new int[]{x1, x2}) {
                city.fill(x, x, 1, 8, z, z, Blocks.DARK_OAK_LOG.defaultBlockState());
            }
        }

        for (int y = 1; y <= 7; y++) {
            for (int x = x1 + 1; x < x2; x++) {
                if (Math.floorMod(x, 4) != 0) {
                    city.set(x, y, z1, Blocks.STAINED_GLASS_PANE.gray().defaultBlockState());
                }
                city.set(x, y, z2, Blocks.STAINED_GLASS_PANE.gray().defaultBlockState());
            }
            for (int z = z1 + 1; z < z2; z++) {
                if (Math.floorMod(z, 4) != 0) {
                    city.set(x1, y, z, Blocks.STAINED_GLASS_PANE.gray().defaultBlockState());
                    city.set(x2, y, z, Blocks.STAINED_GLASS_PANE.gray().defaultBlockState());
                }
            }
        }
        for (int x = -5; x <= 5; x++) {
            city.set(x, 1, z1, Blocks.AIR.defaultBlockState());
            city.set(x, 2, z1, Blocks.AIR.defaultBlockState());
            city.set(x, 1, z2, Blocks.AIR.defaultBlockState());
            city.set(x, 2, z2, Blocks.AIR.defaultBlockState());
        }

        city.fill(x1 - 1, x2 + 1, 8, 8, z1 - 1, z2 + 1,
                Blocks.DARK_OAK_SLAB.defaultBlockState());
        hipRoof(city, x1 - 2, x2 + 2, z1 - 2, z2 + 2, 9, Blocks.SPRUCE_PLANKS,
                Blocks.DARK_OAK_PLANKS);
        buildMarketTower(city, cx, z1 + 1, 22);

        for (int x : new int[]{-8, 8}) {
            city.fill(x, x, 1, 5, -3, 3, Blocks.DARK_OAK_LOG.defaultBlockState());
        }
        for (int z = -3; z <= 3; z++) {
            city.set(0, 1, z, Blocks.DARK_OAK_PLANKS.defaultBlockState());
        }
        city.set(0, 1, -3, ModBlocks.MARKET_CRATE.get().defaultBlockState());
        city.set(0, 2, 3, Blocks.LANTERN.defaultBlockState());

        for (int index = 0; index < STALL_CENTERS.length; index++) {
            int[] stall = STALL_CENTERS[index];
            buildMarketStall(city, stall[0], stall[1], index, random);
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
        placeCrest(city, -8, 12, 0, true, Blocks.WOOL.blue(), Blocks.WOOL.yellow());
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
        Block awningA = (index + random.nextInt(2)) % 2 == 0
                ? Blocks.WOOL.red()
                : Blocks.WOOL.yellow();
        Block awningB = index % 3 == 0 ? Blocks.WOOL.blue() : Blocks.WOOL.white();
        for (int x = centerX - 4; x <= centerX + 4; x++) {
            for (int z = centerZ - 3; z <= centerZ + 3; z++) {
                if (Math.abs(z - centerZ) <= 2 || x == centerX - 4 || x == centerX + 4) {
                    Block roof = Math.floorMod(x + z, 2) == 0 ? awningA : awningB;
                    city.set(x, 4, z, roof.defaultBlockState());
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
        city.set(centerX, 1, centerZ + 3, ModBlocks.MARKET_BANNER.get().defaultBlockState());
        city.set(centerX - 3, 1, centerZ + 3, Blocks.WOOL.blue().defaultBlockState());
        city.set(centerX + 3, 1, centerZ + 3, Blocks.WOOL.yellow().defaultBlockState());
        city.set(centerX - 2, 2, centerZ, Blocks.HAY_BLOCK.defaultBlockState());
    }

    private static void buildCivicDistrict(Builder city, RandomSource random) {
        for (int index = 0; index < FUNCTION_CENTERS.length; index++) {
            int[] center = FUNCTION_CENTERS[index];
            buildCivicBuilding(city, center[0], center[1], index, random);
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
            int type = (index + random.nextInt(3)) % 4;
            buildResidentialHouse(city, cx, cz, index, type, random);
        }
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
        for (int y = 1; y <= 14; y++) {
            for (int coordinate = -CITY_EDGE; coordinate <= CITY_EDGE; coordinate++) {
                if (Math.abs(coordinate) <= 7) {
                    continue;
                }
                for (int offset = 0; offset < 3; offset++) {
                    BlockState wall = wallBlock(coordinate + y, offset + y);
                    city.set(coordinate, y, -WALL_EDGE + offset, wall);
                    city.set(coordinate, y, WALL_EDGE + offset, wall);
                    city.set(-WALL_EDGE + offset, y, coordinate, wall);
                    city.set(WALL_EDGE + offset, y, coordinate, wall);
                }
            }
        }
        for (int coordinate = -CITY_EDGE; coordinate <= CITY_EDGE; coordinate += 2) {
            if (Math.abs(coordinate) <= 7) {
                continue;
            }
            city.set(coordinate, 15, -WALL_EDGE, Blocks.STONE_BRICK_WALL.defaultBlockState());
            city.set(coordinate, 15, WALL_EDGE + 2, Blocks.STONE_BRICK_WALL.defaultBlockState());
            city.set(-WALL_EDGE, 15, coordinate, Blocks.STONE_BRICK_WALL.defaultBlockState());
            city.set(WALL_EDGE + 2, 15, coordinate, Blocks.STONE_BRICK_WALL.defaultBlockState());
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

    private static void buildWallTower(Builder city, int cx, int cz) {
        city.clear(cx - 5, cx + 5, 1, 28, cz - 5, cz + 5);
        city.fill(cx - 4, cx + 4, 1, 20, cz - 4, cz + 4,
                Blocks.DEEPSLATE_BRICKS.defaultBlockState());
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
        city.clear(cx - 11, cx + 11, 1, 25, cz - 5, cz + 5);
        city.fill(cx - 10, cx + 10, 6, 18, cz - 3, cz + 3,
                Blocks.STONE_BRICKS.defaultBlockState());
        for (int x = cx - 10; x <= cx + 10; x++) {
            for (int y = 7; y <= 10; y++) {
                if (Math.abs(x - cx) <= 5) {
                    city.set(x, y, cz - 4, Blocks.AIR.defaultBlockState());
                    city.set(x, y, cz + 4, Blocks.AIR.defaultBlockState());
                }
            }
        }
        city.fill(cx - 11, cx + 11, 19, 19, cz - 4, cz + 4,
                Blocks.STONE_BRICK_SLAB.defaultBlockState());
        for (int x = cx - 11; x <= cx + 11; x += 2) {
            city.set(x, 20, cz - 4, Blocks.STONE_BRICK_WALL.defaultBlockState());
            city.set(x, 20, cz + 4, Blocks.STONE_BRICK_WALL.defaultBlockState());
        }
        for (int x : new int[]{cx - 10, cx + 10}) {
            city.set(x, 11, cz - 4, ModBlocks.MARKET_BANNER.get().defaultBlockState());
            city.set(x, 12, cz - 4, Blocks.WOOL.yellow().defaultBlockState());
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
        return Blocks.STONE_BRICKS.defaultBlockState();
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
        placeCrest(city, -8, -75, 8, true, Blocks.WOOL.blue(), Blocks.WOOL.yellow());
        placeCrest(city, -8, 75, 8, true, Blocks.WOOL.blue(), Blocks.WOOL.yellow());
        placeCrest(city, -8, 10, 0, true, Blocks.WOOL.black(), Blocks.WOOL.yellow());
        for (int[] pos : new int[][]{
                {-60, -60}, {60, -60}, {-60, 60}, {60, 60}
        }) {
            city.set(pos[0], 1, pos[1], Blocks.WOOL.blue().defaultBlockState());
            city.set(pos[0], 2, pos[1], Blocks.WOOL.yellow().defaultBlockState());
            city.set(pos[0], 3, pos[1], Blocks.LANTERN.defaultBlockState());
        }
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
            city.fill(cx - 3, cx + 3, 1, 1, cz - 2, cz + 2,
                    Blocks.GRASS_BLOCK.defaultBlockState());
            city.fill(cx - 3, cx + 3, 1, 1, cz - 2, cz - 2,
                    Blocks.STONE_BRICK_WALL.defaultBlockState());
            city.fill(cx - 3, cx + 3, 1, 1, cz + 2, cz + 2,
                    Blocks.STONE_BRICK_WALL.defaultBlockState());
            if (index % 2 == 0) {
                buildSmallTree(city, cx, cz, random.nextBoolean());
            } else {
                city.set(cx - 1, 2, cz,
                        Blocks.AZALEA_LEAVES.defaultBlockState());
                city.set(cx + 1, 2, cz,
                        Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState());
                city.set(cx, 2, cz - 1, Blocks.POPPY.defaultBlockState());
                city.set(cx, 2, cz + 1, Blocks.DANDELION.defaultBlockState());
            }
            city.set(cx, 2, cz + 3, Blocks.LANTERN.defaultBlockState());
            city.set(cx, 1, cz + 3, Blocks.STONE_BRICK_WALL.defaultBlockState());
        }
        for (int coordinate = -60; coordinate <= 60; coordinate += 12) {
            if (Math.abs(coordinate) > 8) {
                city.set(coordinate, 1, -33, Blocks.STONE_BRICK_WALL.defaultBlockState());
                city.set(coordinate, 2, -33, Blocks.LANTERN.defaultBlockState());
                city.set(coordinate, 1, 33, Blocks.STONE_BRICK_WALL.defaultBlockState());
                city.set(coordinate, 2, 33, Blocks.LANTERN.defaultBlockState());
                city.set(-33, 1, coordinate, Blocks.STONE_BRICK_WALL.defaultBlockState());
                city.set(-33, 2, coordinate, Blocks.LANTERN.defaultBlockState());
                city.set(33, 1, coordinate, Blocks.STONE_BRICK_WALL.defaultBlockState());
                city.set(33, 2, coordinate, Blocks.LANTERN.defaultBlockState());
            }
        }
    }

    private static void buildSmallTree(Builder city, int cx, int cz, boolean cherry) {
        city.fill(cx, cx, 2, 5, cz, cz, Blocks.OAK_LOG.defaultBlockState());
        Block leaves = cherry ? Blocks.CHERRY_LEAVES : Blocks.OAK_LEAVES;
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                int distance = Math.abs(x) + Math.abs(z);
                if (distance <= 3) {
                    city.set(cx + x, 5, cz + z, leaves.defaultBlockState());
                    city.set(cx + x, 6, cz + z, leaves.defaultBlockState());
                }
            }
        }
        city.set(cx, 7, cz, leaves.defaultBlockState());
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
            Block foreground
    ) {
        for (int row = 0; row < CREST_910.length; row++) {
            String pattern = CREST_910[row];
            for (int column = 0; column < pattern.length(); column++) {
                Block block = pattern.charAt(column) == '1' ? foreground : background;
                city.set(
                        alongX ? startX + column : startX,
                        baseY + row,
                        alongX ? startZ : startZ + column,
                        block.defaultBlockState()
                );
            }
        }
    }

    private static int[][] createHouseCenters() {
        List<int[]> result = new ArrayList<>();
        for (int x : new int[]{-64, 64}) {
            for (int z : new int[]{-44, -30, -16, 16, 30, 44}) {
                result.add(new int[]{x, z});
            }
        }
        for (int z : new int[]{-64, 64}) {
            for (int x : new int[]{-44, -30, -16, 16, 30, 44}) {
                result.add(new int[]{x, z});
            }
        }
        return result.toArray(int[][]::new);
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
                ""
        ));
        for (int index = 0; index < STALL_CENTERS.length; index++) {
            int[] stall = STALL_CENTERS[index];
            tasks.add(new PopulationTask(
                    PopulationKind.STALL,
                    floor.offset(stall[0], 1, stall[1] + 2),
                    "910 摊主",
                    index,
                    "",
                    ""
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
                    ""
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
                    ""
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

    static boolean populationTaskExists(ServerLevel level, PopulationTask task) {
        net.minecraft.world.phys.AABB near =
                new net.minecraft.world.phys.AABB(task.pos()).inflate(1.75);
        return switch (task.kind()) {
            case VENDOR -> !level.getEntitiesOfClass(
                    MarketVendor.class,
                    near.inflate(12.0)
            ).isEmpty();
            case STALL -> !level.getEntitiesOfClass(
                    Villager.class,
                    near,
                    villager -> villager.entityTags().contains("townmarket910_stall_vendor")
            ).isEmpty();
            case FAMILY -> !level.getEntitiesOfClass(
                    TownResident.class,
                    near,
                    resident -> !resident.entityTags().contains(TownResident.SPECIAL_TAG)
            ).isEmpty();
            case SPECIAL -> !level.getEntitiesOfClass(
                    TownResident.class,
                    near,
                    resident -> resident.entityTags().contains(TownResident.SPECIAL_TAG)
            ).isEmpty();
            case GUARD -> !level.getEntitiesOfClass(MarketGuard.class, near).isEmpty();
        };
    }

    static boolean spawnPopulationTask(ServerLevel level, PopulationTask task) {
        return switch (task.kind()) {
            case VENDOR -> VillageMarketStall.spawnConfiguredVendor(
                    level,
                    task.pos(),
                    180.0F
            ) != null;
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
            case SPECIAL -> TownResident.spawnSpecial(
                    level,
                    task.pos(),
                    task.variant(),
                    task.name()
            ) != null;
            case GUARD -> MarketGuard.spawn(
                    level,
                    task.pos(),
                    0.0F,
                    task.role()
            ) != null;
        };
    }

    private static List<BlockPos> guardPositions(BlockPos floor) {
        List<BlockPos> positions = new ArrayList<>();
        for (int z : new int[]{-WALL_EDGE, WALL_EDGE}) {
            for (int x : new int[]{-51, -33, -15, 15, 33, 51}) {
                positions.add(floor.offset(x, 15, z));
            }
        }
        for (int x : new int[]{-WALL_EDGE, WALL_EDGE}) {
            for (int z : new int[]{-51, -33, -15, 15, 33, 51}) {
                positions.add(floor.offset(x, 15, z));
            }
        }
        positions.addAll(List.of(
                floor.offset(0, 1, -72),
                floor.offset(0, 1, 72),
                floor.offset(-72, 1, 0),
                floor.offset(72, 1, 0),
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
            for (int guard = 0; guard < 6; guard++) {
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

    private static final class Builder {
        private final BlockPos floor;
        private final Setter setter;
        private final BoundingBox bounds;

        private Builder(BlockPos floor, Setter setter, BoundingBox bounds) {
            this.floor = floor;
            this.setter = setter;
            this.bounds = bounds;
        }

        private void set(int x, int y, int z, BlockState state) {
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
            BlockPos min = floor.offset(x1, y1, z1);
            BlockPos max = floor.offset(x2, y2, z2);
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
    }
}
