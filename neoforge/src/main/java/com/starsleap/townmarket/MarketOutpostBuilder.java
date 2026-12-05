package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.resources.ResourceKey;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class MarketOutpostBuilder {
    private static final String[] ROOF_910 = {
            "111.1.111",
            "101.1.101",
            "111.1.101",
            "001.1.101",
            "111.1.111"
    };
    private static final String[] CREST_910 = {
            "111.010.111",
            "101.110.101",
            "111.010.111"
    };
    private static final int[][] FLAG_POSITIONS = {
            {-7, -4}, {7, -4}, {-7, 4}, {7, 4}
    };
    private static final int[][] CHEST_POSITIONS = {
            {-4, 1}, {4, 1}
    };
    private static final int[][] STALL_CENTERS = {
            {-21, -12}, {-21, 0}, {-21, 12},
            {-14, -12}, {-14, 12},
            {14, -12}, {14, 12},
            {21, -12}, {21, 0}, {21, 12}
    };
    private static final int[][] HOUSE_CENTERS = createHouseCenters();
    private static final int[][] FUNCTION_CENTERS = {
            {-34, -22}, {-34, 0}, {-34, 22},
            {34, -22}, {34, 0}, {34, 22}
    };
    private static final List<String> BUILDING_NAMES = List.of(
            "铁匠铺",
            "旅店",
            "粮仓",
            "礼拜堂",
            "卫兵营房",
            "城镇仓库"
    );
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

    private MarketOutpostBuilder() {
    }

    private static int[][] createHouseCenters() {
        List<int[]> result = new ArrayList<>();
        for (int x : new int[]{-44, 44}) {
            for (int z : new int[]{-44, -32, -20, -8, 8, 32, 44}) {
                result.add(new int[]{x, z});
            }
        }
        for (int x : new int[]{-30, -18, 18, 30}) {
            result.add(new int[]{x, -44});
            result.add(new int[]{x, 44});
        }
        return result.toArray(int[][]::new);
    }

    static BlockPos build(BlockPos floor, RandomSource random, Setter setter) {
        buildFoundation(floor, setter);
        buildPromenade(floor, setter);
        buildPavilion(floor, setter);
        buildMarketStalls(floor, setter);
        buildFunctionBuildings(floor, setter);
        buildResidentialHouses(floor, setter);
        buildTownWalls(floor, setter);
        buildMoatAndDrawbridges(floor, setter);
        buildRoof(floor, setter);
        buildFlags(floor, setter);
        return floor.offset(0, 1, 3);
    }

    private static void buildFoundation(BlockPos floor, Setter setter) {
        for (int x = -52; x <= 52; x++) {
            for (int z = -52; z <= 52; z++) {
                BlockState stone = Math.floorMod(x + z, 4) == 0
                        ? Blocks.POLISHED_DEEPSLATE.defaultBlockState()
                        : Blocks.DEEPSLATE_TILES.defaultBlockState();
                if (Math.floorMod(x, 4) == 0 && Math.floorMod(z, 4) == 0) {
                    for (int y = -16; y <= -1; y++) {
                        setter.set(floor.offset(x, y, z), stone);
                    }
                }
                setter.set(floor.offset(x, 0, z), stone);
            }
        }
        for (int x = -53; x <= 53; x++) {
            for (int z = -53; z <= 53; z++) {
                if (Math.abs(x) == 53 || Math.abs(z) == 53) {
                    setter.set(
                            floor.offset(x, -1, z),
                            Blocks.POLISHED_BLACKSTONE.defaultBlockState()
                    );
                }
            }
        }
    }

    private static void buildPromenade(BlockPos floor, Setter setter) {
        for (int z = -51; z <= 51; z++) {
            for (int x = -5; x <= 5; x++) {
                setter.set(
                        floor.offset(x, 0, z),
                        Math.floorMod(x + z, 5) == 0
                                ? Blocks.GRAVEL.defaultBlockState()
                                : ModBlocks.MARKET_ROAD.get().defaultBlockState()
                );
            }
            if (Math.floorMod(z, 7) == 0) {
                setter.set(
                        floor.offset(0, 0, z),
                        Blocks.STONE_BRICKS.defaultBlockState()
                );
            }
            for (int x : new int[]{-7, -6, 6, 7}) {
                setter.set(
                        floor.offset(x, 0, z),
                        ModBlocks.MARKET_TILE.get().defaultBlockState()
                );
            }
            if (Math.floorMod(z, 6) == 0) {
                setter.set(
                        floor.offset(-7, 1, z),
                        ModBlocks.MARKET_LAMP.get().defaultBlockState()
                );
                setter.set(
                        floor.offset(7, 1, z),
                        ModBlocks.MARKET_LAMP.get().defaultBlockState()
                );
            }
        }
        for (int x = -50; x <= 50; x++) {
            for (int z : new int[]{-45, -44, 44, 45}) {
                setter.set(
                        floor.offset(x, 0, z),
                        Math.floorMod(x + z, 4) == 0
                                ? Blocks.GRAVEL.defaultBlockState()
                                : ModBlocks.MARKET_ROAD.get().defaultBlockState()
                );
            }
            if (Math.floorMod(x, 6) == 0) {
                setter.set(
                        floor.offset(x, 0, -45),
                        Blocks.STONE_BRICKS.defaultBlockState()
                );
                setter.set(
                        floor.offset(x, 0, 45),
                        Blocks.STONE_BRICKS.defaultBlockState()
                );
            }
        }
        for (int x : new int[]{-12, -11, 11, 12}) {
            for (int z = -48; z <= 48; z++) {
                setter.set(
                        floor.offset(x, 0, z),
                        Math.floorMod(z, 3) == 0
                                ? ModBlocks.MARKET_ROAD.get().defaultBlockState()
                                : Blocks.GRAVEL.defaultBlockState()
                );
            }
        }
        placeCrest(floor, -5, 20, true, ModBlocks.MARKET_TILE.get(), setter);
        for (int[] planter : new int[][]{
                {-10, -14}, {10, -14}, {-10, 15}, {10, 15},
                {-38, -42}, {38, -42}, {-38, 42}, {38, 42}
        }) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -1; z <= 1; z++) {
                    setter.set(
                            floor.offset(planter[0] + x, 1, planter[1] + z),
                            ModBlocks.MARKET_PLANTER.get().defaultBlockState()
                    );
                    setter.set(
                            floor.offset(planter[0] + x, 2, planter[1] + z),
                            Math.floorMod(x + z, 2) == 0
                                    ? Blocks.AZALEA_LEAVES.defaultBlockState()
                                    : Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState()
                    );
                }
            }
        }
        for (int[] post : new int[][]{{-6, 18}, {6, 18}}) {
            for (int y = 1; y <= 3; y++) {
                setter.set(
                        floor.offset(post[0], y, post[1]),
                        Blocks.POLISHED_BLACKSTONE.defaultBlockState()
                );
            }
        }
        for (int x = -6; x <= 6; x++) {
            setter.set(
                    floor.offset(x, 4, 18),
                    Math.floorMod(x, 2) == 0
                            ? Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState()
                            : Blocks.WOOL.blue().defaultBlockState()
            );
            if (Math.floorMod(x, 3) == 0) {
                setter.set(floor.offset(x, 3, 18),
                        Blocks.LANTERN.defaultBlockState());
            }
        }
        setter.set(floor.offset(-6, 3, 18),
                ModBlocks.MARKET_BANNER.get().defaultBlockState());
        setter.set(floor.offset(6, 3, 18),
                ModBlocks.MARKET_BANNER.get().defaultBlockState());
        buildWatchtower(floor, -10, 17, setter);
        buildWatchtower(floor, 10, 17, setter);
    }

    private static void buildResidentialHouses(BlockPos floor, Setter setter) {
        for (int[] house : HOUSE_CENTERS) {
            buildResidentialHouse(floor, house[0], house[1], -1, setter);
        }
    }

    private static void buildFunctionBuildings(BlockPos floor, Setter setter) {
        for (int index = 0; index < FUNCTION_CENTERS.length; index++) {
            int[] building = FUNCTION_CENTERS[index];
            buildResidentialHouse(
                    floor,
                    building[0],
                    building[1],
                    index,
                    setter
            );
        }
    }

    private static void buildResidentialHouse(
            BlockPos floor,
            int centerX,
            int centerZ,
            int index,
            Setter setter
    ) {
        int facade = centerX < 0 ? 1 : -1;
        for (int x = centerX - 3; x <= centerX + 3; x++) {
            for (int z = centerZ - 3; z <= centerZ + 3; z++) {
                setter.set(floor.offset(x, 0, z),
                        Math.floorMod(x + z, 4) == 0
                                ? ModBlocks.MARKET_BRICK.get().defaultBlockState()
                                : ModBlocks.MARKET_FLOOR.get().defaultBlockState());
                setter.set(floor.offset(x, 5, z),
                        Math.floorMod(x + z, 2) == 0
                                ? ModBlocks.MARKET_ROOF_BLUE.get().defaultBlockState()
                                : ModBlocks.MARKET_ROOF_BLACK.get().defaultBlockState());
                if (Math.abs(x - centerX) <= 1) {
                    setter.set(floor.offset(x, 6, z),
                            ModBlocks.MARKET_GOLD_TRIM.get().defaultBlockState());
                }
            }
        }
        for (int y = 1; y <= 4; y++) {
            for (int x = centerX - 3; x <= centerX + 3; x++) {
                for (int z = centerZ - 3; z <= centerZ + 3; z++) {
                    boolean edge = Math.abs(x - centerX) == 3
                            || Math.abs(z - centerZ) == 3;
                    if (!edge) {
                        continue;
                    }
                    boolean door = x == centerX + facade * 3
                            && Math.abs(z - centerZ) <= 1
                            && y <= 2;
                    boolean window = y >= 2
                            && y <= 3
                            && (Math.abs(z - centerZ) == 3
                            || x == centerX + facade * 3)
                            && Math.floorMod(x + z + y, 3) != 0;
                    boolean timber = y == 4
                            || Math.floorMod(x, 3) == 0
                            || Math.floorMod(z, 3) == 0;
                    BlockState wall = y == 1
                            ? ModBlocks.MARKET_BRICK.get().defaultBlockState()
                            : timber
                            ? ModBlocks.MARKET_WOOD_FRAME.get().defaultBlockState()
                            : ModBlocks.MARKET_PLASTER.get().defaultBlockState();
                    setter.set(
                            floor.offset(x, y, z),
                            door ? Blocks.AIR.defaultBlockState()
                                    : window
                                    ? Blocks.STAINED_GLASS_PANE.gray().defaultBlockState()
                                    : wall
                    );
                }
            }
        }
        for (int z = centerZ - 2; z <= centerZ + 2; z++) {
            setter.set(
                    floor.offset(centerX + facade * 4, 2, z),
                    Blocks.DARK_OAK_SLAB.defaultBlockState()
            );
            setter.set(
                    floor.offset(centerX + facade * 4, 3, z),
                    Blocks.DARK_OAK_FENCE.defaultBlockState()
            );
        }
        for (int x = centerX - 2; x <= centerX + 2; x++) {
            setter.set(
                    floor.offset(x, 2, centerZ + facade * 4),
                    Math.floorMod(x, 2) == 0
                            ? ModBlocks.MARKET_AWNING_BLUE.get().defaultBlockState()
                            : ModBlocks.MARKET_AWNING_GOLD.get().defaultBlockState()
            );
        }
        for (int y = 5; y <= 7; y++) {
            setter.set(
                    floor.offset(centerX + 2, y, centerZ - 2),
                    ModBlocks.MARKET_BRICK.get().defaultBlockState()
            );
        }
        setter.set(
                floor.offset(centerX + 2, 8, centerZ - 2),
                Blocks.CAMPFIRE.defaultBlockState()
        );
        decorateFunctionalBuilding(floor, centerX, centerZ, index, facade, setter);
        setter.set(floor.offset(centerX, 2, centerZ),
                Blocks.LANTERN.defaultBlockState());
        setter.set(floor.offset(centerX, 1, centerZ + 2),
                ModBlocks.MARKET_BANNER.get().defaultBlockState());
    }

    private static void decorateFunctionalBuilding(
            BlockPos floor,
            int centerX,
            int centerZ,
            int index,
            int facade,
            Setter setter
    ) {
        if (index < 0) {
            setter.set(floor.offset(centerX, 1, centerZ - 1),
                    Blocks.CRAFTING_TABLE.defaultBlockState());
            setter.set(floor.offset(centerX + 1, 1, centerZ + 1),
                    Blocks.BARREL.defaultBlockState());
            placeBed(floor, centerX - 1, centerZ + 2, facade, setter);
            setter.set(floor.offset(centerX + 2, 1, centerZ - 2),
                    Blocks.CHEST.defaultBlockState());
            return;
        }
        switch (index) {
            case 0 -> {
                setter.set(floor.offset(centerX - 1, 1, centerZ - 2),
                        Blocks.ANVIL.defaultBlockState());
                setter.set(floor.offset(centerX + 1, 1, centerZ - 2),
                        Blocks.SMITHING_TABLE.defaultBlockState());
                setter.set(floor.offset(centerX + 1, 1, centerZ + 1),
                        Blocks.CAULDRON.defaultBlockState());
                setter.set(floor.offset(centerX - 1, 1, centerZ + 1),
                        Blocks.GRINDSTONE.defaultBlockState());
                setter.set(floor.offset(centerX, 1, centerZ + 2),
                        Blocks.CHEST.defaultBlockState());
            }
            case 1 -> {
                for (int z : new int[]{centerZ - 2, centerZ + 1}) {
                    setter.set(floor.offset(centerX - 1, 1, z),
                            Blocks.DARK_OAK_FENCE.defaultBlockState());
                    setter.set(floor.offset(centerX - 1, 2, z),
                            Blocks.DARK_OAK_PRESSURE_PLATE.defaultBlockState());
                }
                placeBed(floor, centerX + 1, centerZ + 2, facade, setter);
                setter.set(floor.offset(centerX, 1, centerZ - 2),
                        Blocks.BARREL.defaultBlockState());
                setter.set(floor.offset(centerX + 2, 1, centerZ - 2),
                        Blocks.CHEST.defaultBlockState());
            }
            case 2 -> {
                for (int z = centerZ - 2; z <= centerZ + 2; z += 2) {
                    for (int x = centerX - 2; x <= centerX - 1; x++) {
                        setter.set(floor.offset(x, 1, z),
                                Blocks.HAY_BLOCK.defaultBlockState());
                        setter.set(floor.offset(x, 2, z),
                                Blocks.HAY_BLOCK.defaultBlockState());
                    }
                }
                setter.set(floor.offset(centerX + 1, 1, centerZ - 1),
                        Blocks.BARREL.defaultBlockState());
                setter.set(floor.offset(centerX + 2, 1, centerZ + 1),
                        Blocks.CHEST.defaultBlockState());
            }
            case 3 -> {
                setter.set(floor.offset(centerX, 1, centerZ - 2),
                        Blocks.LECTERN.defaultBlockState());
                for (int x : new int[]{centerX - 2, centerX + 2}) {
                    setter.set(floor.offset(x, 1, centerZ - 1),
                            ModBlocks.MARKET_BOOKSHELF.get().defaultBlockState());
                    setter.set(floor.offset(x, 2, centerZ - 1),
                            Blocks.LANTERN.defaultBlockState());
                    setter.set(floor.offset(x, 1, centerZ + 1),
                            Blocks.CHEST.defaultBlockState());
                }
            }
            case 4 -> {
                placeBed(floor, centerX - 1, centerZ - 2, facade, setter);
                placeBed(floor, centerX + 1, centerZ - 2, facade, setter);
                for (int x : new int[]{centerX - 2, centerX + 2}) {
                    setter.set(floor.offset(x, 1, centerZ + 1),
                            Blocks.BARREL.defaultBlockState());
                    setter.set(floor.offset(x, 2, centerZ + 1),
                            Blocks.CHEST.defaultBlockState());
                }
            }
            default -> {
                for (int z : new int[]{centerZ - 2, centerZ + 1}) {
                    for (int x : new int[]{centerX - 2, centerX, centerX + 2}) {
                        setter.set(floor.offset(x, 1, z),
                                Blocks.CHEST.defaultBlockState());
                    }
                }
                setter.set(floor.offset(centerX, 1, centerZ),
                        ModBlocks.MARKET_STORAGE.get().defaultBlockState());
            }
        }
    }

    private static void placeBed(
            BlockPos floor,
            int x,
            int z,
            int facade,
            Setter setter
    ) {
        Direction facing = facade > 0 ? Direction.WEST : Direction.EAST;
        setter.set(floor.offset(x, 1, z),
                Blocks.BED.red().defaultBlockState()
                        .setValue(BedBlock.FACING, facing)
                        .setValue(BedBlock.PART, BedPart.FOOT));
        setter.set(floor.offset(x + facade, 1, z),
                Blocks.BED.red().defaultBlockState()
                        .setValue(BedBlock.FACING, facing)
                        .setValue(BedBlock.PART, BedPart.HEAD));
    }

    private static void buildTownWalls(BlockPos floor, Setter setter) {
        for (int x = -50; x <= 50; x++) {
            for (int z : new int[]{-50, -51, 50, 51}) {
                boolean gate = Math.abs(x) <= 5;
                if (gate) {
                    continue;
                }
                for (int y = 1; y <= 7; y++) {
                    setter.set(floor.offset(x, y, z), wallBlock(x, y, z));
                }
                setter.set(
                        floor.offset(x, 8, z),
                        Math.floorMod(x + z, 4) == 0
                                ? Blocks.STONE_BRICK_SLAB.defaultBlockState()
                                : Blocks.STONE_BRICKS.defaultBlockState()
                );
                if (Math.floorMod(x, 2) == 0 && (z == -51 || z == 51)) {
                    setter.set(
                            floor.offset(x, 9, z),
                            Math.floorMod(x, 4) == 0
                                    ? Blocks.STONE_BRICK_SLAB.defaultBlockState()
                                    : Blocks.STONE_BRICKS.defaultBlockState()
                    );
                }
            }
        }
        for (int z = -50; z <= 50; z++) {
            for (int x : new int[]{-50, -51, 50, 51}) {
                for (int y = 1; y <= 7; y++) {
                    setter.set(floor.offset(x, y, z), wallBlock(x, y, z));
                }
                setter.set(
                        floor.offset(x, 8, z),
                        Math.floorMod(x + z, 4) == 0
                                ? Blocks.STONE_BRICK_SLAB.defaultBlockState()
                                : Blocks.STONE_BRICKS.defaultBlockState()
                );
                if (Math.floorMod(z, 2) == 0 && (x == -51 || x == 51)) {
                    setter.set(
                            floor.offset(x, 9, z),
                            Math.floorMod(z, 4) == 0
                                    ? Blocks.STONE_BRICK_SLAB.defaultBlockState()
                                    : Blocks.STONE_BRICKS.defaultBlockState()
                    );
                }
            }
        }
        for (int x = -45; x <= 45; x += 10) {
            if (Math.abs(x) <= 7) {
                continue;
            }
            for (int z : new int[]{-52, 52}) {
                for (int y = 1; y <= 4; y++) {
                    setter.set(
                            floor.offset(x, y, z),
                            y == 4
                                    ? Blocks.STONE_BRICK_SLAB.defaultBlockState()
                                    : wallBlock(x, y, z)
                    );
                }
            }
        }
        for (int z = -45; z <= 45; z += 10) {
            for (int x : new int[]{-52, 52}) {
                for (int y = 1; y <= 4; y++) {
                    setter.set(
                            floor.offset(x, y, z),
                            y == 4
                                    ? Blocks.STONE_BRICK_SLAB.defaultBlockState()
                                    : wallBlock(x, y, z)
                    );
                }
            }
        }
        for (int[] gatePost : new int[][]{
                {-6, -50}, {6, -50}, {-6, 50}, {6, 50}
        }) {
            for (int y = 1; y <= 7; y++) {
                setter.set(
                        floor.offset(gatePost[0], y, gatePost[1]),
                        y == 5
                                ? ModBlocks.MARKET_GOLD_TRIM.get().defaultBlockState()
                                : Blocks.POLISHED_BLACKSTONE.defaultBlockState()
                );
            }
            for (int x = -6; x <= 6; x++) {
                setter.set(
                        floor.offset(x, 8, gatePost[1]),
                        Blocks.STONE_BRICKS.defaultBlockState()
                );
            }
            setter.set(floor.offset(gatePost[0], 8, gatePost[1]),
                    ModBlocks.MARKET_BANNER.get().defaultBlockState());
        }
        for (int z : new int[]{-50, 50}) {
            for (int x : new int[]{-37, -18, 18, 37}) {
                buildWallWatchtower(floor, x, z, setter);
            }
        }
        for (int x : new int[]{-50, 50}) {
            for (int z : new int[]{-37, -18, 18, 37}) {
                buildWallWatchtower(floor, x, z, setter);
            }
        }
        buildGatehouse(floor, -8, -50, setter);
        buildGatehouse(floor, 8, -50, setter);
        buildGatehouse(floor, -8, 50, setter);
        buildGatehouse(floor, 8, 50, setter);
        buildGateStairs(floor, 12, 42, Direction.SOUTH, setter);
        buildGateStairs(floor, -12, 42, Direction.SOUTH, setter);
        buildGateStairs(floor, 12, -42, Direction.NORTH, setter);
        buildGateStairs(floor, -12, -42, Direction.NORTH, setter);
        for (int z : new int[]{-49, 49}) {
            for (int x : new int[]{-25, 25}) {
                placeCrestAt(
                        floor,
                        x - 5,
                        z,
                        5,
                        true,
                        ModBlocks.MARKET_WALL.get(),
                        setter
                );
            }
        }
        for (int x : new int[]{-49, 49}) {
            for (int z : new int[]{-25, 25}) {
                placeCrestAt(
                        floor,
                        x,
                        z - 5,
                        5,
                        false,
                        ModBlocks.MARKET_WALL.get(),
                        setter
                );
            }
        }
    }

    private static BlockState wallBlock(int x, int y, int z) {
        if (y == 1) {
            return Math.floorMod(x + z, 3) == 0
                    ? Blocks.COBBLESTONE.defaultBlockState()
                    : ModBlocks.MARKET_BRICK.get().defaultBlockState();
        }
        if (Math.floorMod(x + z + y, 17) == 0) {
            return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        }
        if (Math.floorMod(x + z + y, 11) == 0) {
            return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        }
        if (Math.floorMod(x * 3 + z, 13) == 0) {
            return ModBlocks.MARKET_WOOD_FRAME.get().defaultBlockState();
        }
        return y <= 2
                ? Blocks.COBBLESTONE.defaultBlockState()
                : ModBlocks.MARKET_WALL.get().defaultBlockState();
    }

    private static void buildGatehouse(
            BlockPos floor,
            int centerX,
            int centerZ,
            Setter setter
    ) {
        for (int x = centerX - 1; x <= centerX + 1; x++) {
            for (int z = centerZ - 1; z <= centerZ + 1; z++) {
                for (int y = 1; y <= 8; y++) {
                    setter.set(floor.offset(x, y, z), wallBlock(x, y, z));
                }
                setter.set(
                        floor.offset(x, 9, z),
                        Math.abs(x - centerX) == 1 && Math.abs(z - centerZ) == 1
                                ? Blocks.STONE_BRICKS.defaultBlockState()
                                : Blocks.AIR.defaultBlockState()
                );
            }
        }
        for (int[] corner : new int[][]{
                {centerX - 1, centerZ - 1}, {centerX + 1, centerZ - 1},
                {centerX - 1, centerZ + 1}, {centerX + 1, centerZ + 1}
        }) {
            setter.set(
                    floor.offset(corner[0], 9, corner[1]),
                    Blocks.STONE_BRICKS.defaultBlockState()
            );
            setter.set(
                    floor.offset(corner[0], 10, corner[1]),
                    Blocks.STONE_BRICKS.defaultBlockState()
            );
            setter.set(
                    floor.offset(corner[0], 11, corner[1]),
                    Blocks.STONE_BRICK_SLAB.defaultBlockState()
            );
        }
        setter.set(
                floor.offset(centerX, 10, centerZ),
                Blocks.LANTERN.defaultBlockState()
        );
    }

    private static void buildGateStairs(
            BlockPos floor,
            int x,
            int startZ,
            Direction outward,
            Setter setter
    ) {
        int direction = outward == Direction.SOUTH ? 1 : -1;
        for (int step = 0; step < 8; step++) {
            int z = startZ + direction * step;
            for (int width = -1; width <= 1; width++) {
                for (int fill = 1; fill <= step; fill++) {
                    setter.set(
                            floor.offset(x + width, fill, z),
                            fill == 1
                                    ? Blocks.COBBLESTONE.defaultBlockState()
                                    : Blocks.STONE_BRICKS.defaultBlockState()
                    );
                }
                setter.set(
                        floor.offset(x + width, step + 1, z),
                        Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                                .setValue(
                                        net.minecraft.world.level.block.StairBlock.FACING,
                                        outward
                                )
                );
            }
        }
    }

    private static void buildWallWatchtower(
            BlockPos floor,
            int centerX,
            int centerZ,
            Setter setter
    ) {
        for (int x = centerX - 1; x <= centerX + 1; x++) {
            for (int z = centerZ - 1; z <= centerZ + 1; z++) {
                for (int y = 1; y <= 7; y++) {
                    setter.set(floor.offset(x, y, z), wallBlock(x, y, z));
                }
                setter.set(
                        floor.offset(x, 8, z),
                        Blocks.STONE_BRICKS.defaultBlockState()
                );
                boolean battlement = Math.abs(x - centerX) == 1
                        && Math.abs(z - centerZ) == 1;
                setter.set(
                        floor.offset(x, 9, z),
                        battlement
                                ? Blocks.STONE_BRICKS.defaultBlockState()
                                : Blocks.AIR.defaultBlockState()
                );
            }
        }
        for (int[] corner : new int[][]{
                {centerX - 1, centerZ - 1}, {centerX + 1, centerZ - 1},
                {centerX - 1, centerZ + 1}, {centerX + 1, centerZ + 1}
        }) {
            setter.set(
                    floor.offset(corner[0], 10, corner[1]),
                    Blocks.STONE_BRICKS.defaultBlockState()
            );
            setter.set(
                    floor.offset(corner[0], 11, corner[1]),
                    Blocks.STONE_BRICK_SLAB.defaultBlockState()
            );
        }
        setter.set(
                floor.offset(centerX, 10, centerZ),
                ModBlocks.MARKET_BANNER.get().defaultBlockState()
        );
    }

    private static void placeCrest(
            BlockPos floor,
            int startX,
            int startZ,
            boolean alongX,
            Block background,
            Setter setter
    ) {
        placeCrestAt(floor, startX, startZ, 1, alongX, background, setter);
    }

    private static void placeCrestAt(
            BlockPos floor,
            int startX,
            int startZ,
            int baseY,
            boolean alongX,
            Block background,
            Setter setter
    ) {
        for (int row = 0; row < CREST_910.length; row++) {
            String pattern = CREST_910[row];
            for (int column = 0; column < pattern.length(); column++) {
                Block block = pattern.charAt(column) == '1'
                        ? Blocks.WOOL.yellow()
                        : background;
                setter.set(
                        alongX
                                ? floor.offset(startX + column, baseY + row, startZ)
                                : floor.offset(startX, baseY + row, startZ + column),
                        block.defaultBlockState()
                );
            }
        }
    }

    private static void buildMoatAndDrawbridges(BlockPos floor, Setter setter) {
        for (int x = -60; x <= 60; x++) {
            for (int z = -58; z <= 58; z++) {
                boolean zChannel = Math.abs(z) >= 55 && Math.abs(z) <= 57;
                boolean xChannel = Math.abs(x) >= 55 && Math.abs(x) <= 57;
                if (!zChannel && !xChannel) {
                    continue;
                }
                setter.set(
                        floor.offset(x, -5, z),
                        Blocks.POLISHED_BLACKSTONE.defaultBlockState()
                );
                // Carve the trench through the existing surface. Merely
                // filling a few blocks below ground leaves the water hidden
                // under grass and makes the moat look like a flat lawn.
                for (int y = -4; y <= 0; y++) {
                    setter.set(
                            floor.offset(x, y, z),
                            Blocks.WATER.defaultBlockState()
                    );
                }
                for (int y = 1; y <= 6; y++) {
                    setter.set(
                            floor.offset(x, y, z),
                            Blocks.AIR.defaultBlockState()
                    );
                }
            }
        }
        for (int coordinate = -60; coordinate <= 60; coordinate++) {
            for (int edge : new int[]{-58, -54, 54, 58}) {
                for (int y = -3; y <= 0; y++) {
                    setter.set(
                            floor.offset(coordinate, y, edge),
                            Blocks.STONE_BRICKS.defaultBlockState()
                    );
                    setter.set(
                            floor.offset(edge, y, coordinate),
                            Blocks.STONE_BRICKS.defaultBlockState()
                    );
                }
            }
        }
        for (int z = -57; z <= 57; z++) {
            if (Math.abs(z) <= 50) {
                continue;
            }
            for (int x = -5; x <= 5; x++) {
                setter.set(
                        floor.offset(x, 0, z),
                        ModBlocks.MARKET_DRAWBRIDGE.get().defaultBlockState()
                );
            }
            for (int x : new int[]{-6, 6}) {
                if (Math.abs(z) > 51) {
                    setter.set(
                            floor.offset(x, 1, z),
                            Blocks.DARK_OAK_FENCE.defaultBlockState()
                    );
                }
            }
        }
    }

    private static void buildWatchtower(
            BlockPos floor,
            int centerX,
            int centerZ,
            Setter setter
    ) {
        for (int x = centerX - 1; x <= centerX + 1; x++) {
            for (int z = centerZ - 1; z <= centerZ + 1; z++) {
                for (int y = 1; y <= 4; y++) {
                    setter.set(
                            floor.offset(x, y, z),
                            y == 4
                                    ? ModBlocks.MARKET_GRATE.get().defaultBlockState()
                                    : Math.abs(x - centerX) == 1
                                    && Math.abs(z - centerZ) == 1
                                    ? Blocks.DARK_OAK_FENCE.defaultBlockState()
                                    : Blocks.AIR.defaultBlockState()
                    );
                }
            }
        }
        setter.set(
                floor.offset(centerX - 1, 5, centerZ - 1),
                Blocks.DARK_OAK_FENCE.defaultBlockState()
        );
        setter.set(
                floor.offset(centerX + 1, 5, centerZ - 1),
                Blocks.DARK_OAK_FENCE.defaultBlockState()
        );
        setter.set(
                floor.offset(centerX - 1, 5, centerZ + 1),
                Blocks.DARK_OAK_FENCE.defaultBlockState()
        );
        setter.set(
                floor.offset(centerX + 1, 5, centerZ + 1),
                Blocks.DARK_OAK_FENCE.defaultBlockState()
        );
        setter.set(
                floor.offset(centerX, 5, centerZ - 1),
                ModBlocks.MARKET_BANNER.get().defaultBlockState()
        );
        setter.set(
                floor.offset(centerX, 6, centerZ),
                Blocks.LANTERN.defaultBlockState()
        );
    }

    private static void buildMarketStalls(BlockPos floor, Setter setter) {
        for (int index = 0; index < STALL_CENTERS.length; index++) {
            int[] stall = STALL_CENTERS[index];
            buildMarketStall(floor, stall[0], stall[1], index, setter);
        }
    }

    private static void buildMarketStall(
            BlockPos floor,
            int centerX,
            int centerZ,
            int index,
            Setter setter
    ) {
        for (int x = centerX - 3; x <= centerX + 3; x++) {
            for (int z = centerZ - 2; z <= centerZ + 2; z++) {
                setter.set(floor.offset(x, 0, z),
                        Math.floorMod(x + z, 3) == 0
                                ? Blocks.DARK_OAK_PLANKS.defaultBlockState()
                                : Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                setter.set(floor.offset(x, 3, z),
                        Math.floorMod(x, 2) == 0
                                ? ModBlocks.MARKET_AWNING_BLUE.get().defaultBlockState()
                                : ModBlocks.MARKET_AWNING_GOLD.get().defaultBlockState());
            }
        }
        for (int x : new int[]{centerX - 3, centerX + 3}) {
            for (int z : new int[]{centerZ - 2, centerZ + 2}) {
                for (int y = 1; y <= 3; y++) {
                    setter.set(
                            floor.offset(x, y, z),
                            indexStyleBeam(x, z)
                    );
                }
            }
        }
        for (int x = centerX - 2; x <= centerX + 2; x++) {
            setter.set(floor.offset(x, 1, centerZ + 1),
                    Blocks.DARK_OAK_SLAB.defaultBlockState());
        }
        setter.set(floor.offset(centerX - 2, 1, centerZ - 1),
                ModBlocks.MARKET_STORAGE.get().defaultBlockState());
        setter.set(floor.offset(centerX, 1, centerZ - 1),
                STALL_WORKSTATIONS[index].defaultBlockState());
        setter.set(floor.offset(centerX + 2, 1, centerZ - 1),
                ModBlocks.MARKET_STOCK_CHEST.get().defaultBlockState());
        setter.set(floor.offset(centerX, 4, centerZ),
                Blocks.LANTERN.defaultBlockState());
        setter.set(floor.offset(centerX, 1, centerZ + 2),
                ModBlocks.MARKET_BANNER.get().defaultBlockState());
    }

    private static BlockState indexStyleBeam(int x, int z) {
        return Math.abs(x) % 2 == 0
                ? ModBlocks.MARKET_BEAM.get().defaultBlockState()
                : Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
    }

    private static void buildPavilion(BlockPos floor, Setter setter) {
        for (int x = -9; x <= 9; x++) {
            setter.set(floor.offset(x, 1, -3),
                    Blocks.DARK_OAK_PLANKS.defaultBlockState());
            setter.set(floor.offset(x, 2, -3),
                    Math.floorMod(x, 3) == 0
                            ? Blocks.DEEPSLATE_TILES.defaultBlockState()
                            : Blocks.STAINED_GLASS_PANE.gray().defaultBlockState());
        }
        for (int[] corner : new int[][]{
                {-9, -5}, {9, -5}, {-9, 6}, {9, 6}
        }) {
            for (int y = 1; y <= 4; y++) {
                setter.set(
                        floor.offset(corner[0], y, corner[1]),
                        Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState()
                );
            }
        }
        for (int x = -8; x <= 8; x++) {
            setter.set(floor.offset(x, 1, 1),
                    Blocks.DARK_OAK_PLANKS.defaultBlockState());
            if (Math.floorMod(x, 3) == 0) {
                setter.set(floor.offset(x, 3, 1),
                        Blocks.DARK_OAK_FENCE.defaultBlockState());
            }
        }
        for (int z = -2; z <= 0; z++) {
            for (int x : new int[]{-9, 9}) {
                setter.set(floor.offset(x, 1, z),
                        Blocks.DARK_OAK_PLANKS.defaultBlockState());
                setter.set(floor.offset(x, 2, z),
                        ModBlocks.MARKET_BOOKSHELF.get().defaultBlockState());
            }
        }
        for (int[] chest : CHEST_POSITIONS) {
            setter.set(floor.offset(chest[0], 1, chest[1]),
                    ModBlocks.MARKET_STOCK_CHEST.get().defaultBlockState()
                            .setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        }
        setter.set(floor.offset(0, 1, 1),
                Blocks.DARK_OAK_SLAB.defaultBlockState());
        setter.set(floor.offset(0, 2, -2),
                Blocks.LANTERN.defaultBlockState());
        setter.set(floor.offset(-5, 2, -2),
                Blocks.LANTERN.defaultBlockState());
        setter.set(floor.offset(5, 2, -2),
                Blocks.LANTERN.defaultBlockState());
        setter.set(floor.offset(0, 0, 3),
                ModBlocks.MARKET_PEDESTAL.get().defaultBlockState());
    }

    private static void buildRoof(BlockPos floor, Setter setter) {
        for (int x = -10; x <= 10; x++) {
            for (int z = -7; z <= 7; z++) {
                BlockState roof = Math.abs(z) == 7 || Math.abs(x) == 10
                        ? Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState()
                        : Blocks.WOOL.blue().defaultBlockState();
                setter.set(floor.offset(x, 4, z), roof);
            }
        }
        int startX = -4;
        int startZ = -2;
        for (int row = 0; row < ROOF_910.length; row++) {
            String pattern = ROOF_910[row];
            for (int column = 0; column < pattern.length(); column++) {
                setter.set(
                        floor.offset(startX + column, 4, startZ + row),
                        pattern.charAt(column) == '1'
                                ? Blocks.WOOL.yellow().defaultBlockState()
                                : Blocks.WOOL.black().defaultBlockState()
                );
            }
        }
        for (int x = -7; x <= 7; x += 2) {
            setter.set(floor.offset(x, 3, 6),
                    Blocks.DARK_OAK_FENCE.defaultBlockState());
            setter.set(floor.offset(x, 2, 6),
                    Blocks.LANTERN.defaultBlockState());
        }
    }

    private static void buildFlags(BlockPos floor, Setter setter) {
        for (int[] position : FLAG_POSITIONS) {
            setter.set(floor.offset(position[0], 1, position[1]),
                    ModBlocks.MARKET_BANNER.get().defaultBlockState());
        }
    }

    static List<BlockPos> bannerPositions(BlockPos floor) {
        List<BlockPos> result = new ArrayList<>();
        for (int[] position : FLAG_POSITIONS) {
            result.add(floor.offset(position[0], 1, position[1]));
        }
        for (int[] stall : STALL_CENTERS) {
            result.add(floor.offset(stall[0], 1, stall[1] + 2));
        }
        for (int[] house : HOUSE_CENTERS) {
            int facade = house[0] < 0 ? 1 : -1;
            result.add(floor.offset(house[0] + facade * 3, 3, house[1]));
        }
        for (int[] building : FUNCTION_CENTERS) {
            int facade = building[0] < 0 ? 1 : -1;
            result.add(floor.offset(building[0] + facade * 3, 3, building[1]));
        }
        result.add(floor.offset(-6, 3, 18));
        result.add(floor.offset(6, 3, 18));
        result.add(floor.offset(-10, 5, 16));
        result.add(floor.offset(10, 5, 16));
        for (int[] gatePost : new int[][]{
                {-6, -50}, {6, -50}, {-6, 50}, {6, 50}
        }) {
            result.add(floor.offset(gatePost[0], 4, gatePost[1]));
        }
        for (int z : new int[]{-50, 50}) {
            for (int x : new int[]{-37, -18, 18, 37}) {
                result.add(floor.offset(x, 10, z));
            }
        }
        for (int x : new int[]{-50, 50}) {
            for (int z : new int[]{-37, -18, 18, 37}) {
                result.add(floor.offset(x, 10, z));
            }
        }
        return result;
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
        populateFunctionalBuildingChests(level, floor);
    }

    private static void populateFunctionalBuildingChests(
            ServerLevel level,
            BlockPos floor
    ) {
        for (int index = 0; index < FUNCTION_CENTERS.length; index++) {
            int[] center = FUNCTION_CENTERS[index];
            ResourceKey<LootTable> lootTable = ResourceKey.create(
                    Registries.LOOT_TABLE,
                    Identifier.fromNamespaceAndPath(
                            "minecraft",
                            BUILDING_LOOT.get(index)
                    )
            );
            for (int x = center[0] - 3; x <= center[0] + 3; x++) {
                for (int z = center[1] - 3; z <= center[1] + 3; z++) {
                    for (int y = 1; y <= 2; y++) {
                        BlockPos pos = floor.offset(x, y, z);
                        if (!level.getBlockState(pos).is(Blocks.CHEST)
                                || !(level.getBlockEntity(pos)
                                instanceof ChestBlockEntity chest)) {
                            continue;
                        }
                        if (chest.getCustomName() != null) {
                            continue;
                        }
                        chest.setComponents(DataComponentMap.builder()
                                .set(DataComponents.CUSTOM_NAME, Component.literal(
                                        BUILDING_NAMES.get(index) + "物资箱"
                                ))
                                .build());
                        chest.setLootTable(lootTable);
                        chest.setLootTableSeed(
                                pos.asLong() ^ (level.getGameTime() * 31L)
                        );
                        chest.setChanged();
                    }
                }
            }
        }
    }

    static void populateResidents(ServerLevel level, BlockPos floor) {
        for (int index = 0; index < STALL_CENTERS.length; index++) {
            int[] stall = STALL_CENTERS[index];
            BlockPos spawnPos = floor.offset(stall[0], 1, stall[1]);
            if (!level.getEntitiesOfClass(
                    Villager.class,
                    new net.minecraft.world.phys.AABB(spawnPos).inflate(1.5),
                    villager -> villager.entityTags().contains("townmarket910_stall_vendor")
            ).isEmpty()) {
                continue;
            }
            Villager vendor = EntityTypes.VILLAGER.spawn(
                    level, spawnPos, EntitySpawnReason.STRUCTURE);
            if (vendor != null) {
                vendor.setPersistenceRequired();
                vendor.setNoAi(true);
                vendor.setVillagerData(vendor.getVillagerData()
                        .withProfession(level.registryAccess(), STALL_PROFESSIONS.get(index))
                        .withLevel(2));
                vendor.setVillagerXp(20);
                vendor.setCustomName(Component.literal("910 摊主"));
                vendor.setCustomNameVisible(false);
                vendor.addTag("townmarket910_stall_vendor");
            }
        }
    }

    static void populateTownResidents(ServerLevel level, BlockPos floor) {
        int[][] memberOffsets = {
                {-1, -1}, {1, -1}, {0, 1}, {-2, 1}, {2, 1}, {0, -2}
        };
        int[] variants = {0, 5, 3, 6, 7, 4};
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
                if (member == 5 && family >= 10) {
                    continue;
                }
                int[] offset = memberOffsets[member];
                BlockPos spawnPos = floor.offset(
                        house[0] + offset[0],
                        1,
                        house[1] + offset[1]
                );
                boolean occupied = level.getEntitiesOfClass(
                        TownResident.class,
                        new net.minecraft.world.phys.AABB(spawnPos).inflate(1.5)
                ).stream().anyMatch(resident ->
                        !resident.entityTags().contains(TownResident.SPECIAL_TAG)
                );
                if (occupied) {
                    continue;
                }
                int variant = variants[member];
                if (member == 4) {
                    variant = family % 2 == 0 ? 7 : 1;
                } else if (member == 5) {
                    variant = family % 2 == 0 ? 11 : 8;
                }
                TownResident resident = TownResident.spawn(
                        level,
                        spawnPos,
                        variant,
                        names[member]
                );
                if (resident != null) {
                    resident.addTag("townmarket910_family_" + (family + 1));
                }
            }
        }
        int[] specialVariants = {2, 5, 0, 4, 1, 0};
        for (int index = 0; index < FUNCTION_CENTERS.length; index++) {
            int[] building = FUNCTION_CENTERS[index];
            BlockPos spawnPos = floor.offset(building[0] + 2, 1, building[1] + 2);
            boolean occupied = level.getEntitiesOfClass(
                    TownResident.class,
                    new net.minecraft.world.phys.AABB(spawnPos).inflate(2.0),
                    resident -> resident.entityTags().contains(TownResident.SPECIAL_TAG)
            ).stream().findAny().isPresent();
            if (!occupied) {
                TownResident.spawnSpecial(
                        level,
                        spawnPos,
                        specialVariants[index],
                        SPECIAL_NAMES.get(index)
                );
            }
        }
    }

    static int spawnNearbyPopulation(
            ServerLevel level,
            BlockPos floor,
            int budget
    ) {
        int remaining = budget;
        for (PopulationTask task : populationTasks(floor)) {
            if (remaining <= 0) {
                break;
            }
            if (!isVisibleToPlayer(level, task.pos())
                    || populationTaskExists(level, task)
                    || !hasSpawnRoom(level, task.pos())) {
                continue;
            }
            if (spawnPopulationTask(level, task)) {
                remaining--;
            }
        }
        return budget - remaining;
    }

    static boolean hasSpawnRoom(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty();
    }

    static List<PopulationTask> populationTasks(BlockPos floor) {
        List<PopulationTask> tasks = new ArrayList<>();
        tasks.add(new PopulationTask(
                PopulationKind.VENDOR,
                floor.offset(0, 1, 3),
                "",
                0,
                "",
                ""
        ));
        for (int index = 0; index < STALL_CENTERS.length; index++) {
            int[] stall = STALL_CENTERS[index];
            tasks.add(new PopulationTask(
                    PopulationKind.STALL,
                    floor.offset(stall[0], 1, stall[1]),
                    "910 摊主",
                    index,
                    "",
                    ""
            ));
        }
        int[][] memberOffsets = {
                {-1, -1}, {1, -1}, {0, 1}, {-2, 1}, {2, 1}, {0, -2}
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
                if (member == 5 && family >= 10) {
                    continue;
                }
                int[] offset = memberOffsets[member];
                int variant = familyVariants[member];
                if (member == 4) {
                    variant = family % 2 == 0 ? 7 : 1;
                } else if (member == 5) {
                    variant = family % 2 == 0 ? 11 : 8;
                }
                tasks.add(new PopulationTask(
                        PopulationKind.FAMILY,
                        floor.offset(
                                house[0] + offset[0],
                                1,
                                house[1] + offset[1]
                        ),
                        names[member],
                        variant,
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
                    floor.offset(building[0] + 2, 1, building[1] + 2),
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

    static boolean populationTaskExists(
            ServerLevel level,
            PopulationTask task
    ) {
        net.minecraft.world.phys.AABB near =
                new net.minecraft.world.phys.AABB(task.pos()).inflate(1.75);
        return switch (task.kind()) {
            case VENDOR -> !level.getEntitiesOfClass(
                    MarketVendor.class,
                    near.inflate(8.0)
            ).isEmpty();
            case STALL -> !level.getEntitiesOfClass(
                    Villager.class,
                    near,
                    villager -> villager.entityTags().contains(
                            "townmarket910_stall_vendor"
                    )
            ).isEmpty();
            case FAMILY -> !level.getEntitiesOfClass(
                    TownResident.class,
                    near,
                    resident -> !resident.entityTags().contains(
                            TownResident.SPECIAL_TAG
                    )
            ).isEmpty();
            case SPECIAL -> !level.getEntitiesOfClass(
                    TownResident.class,
                    near,
                    resident -> resident.entityTags().contains(
                            TownResident.SPECIAL_TAG
                    )
            ).isEmpty();
            case GUARD -> !level.getEntitiesOfClass(
                    MarketGuard.class,
                    near
            ).isEmpty();
        };
    }

    static boolean spawnPopulationTask(
            ServerLevel level,
            PopulationTask task
    ) {
        return switch (task.kind()) {
            case VENDOR -> VillageMarketStall.spawnConfiguredVendor(
                    level,
                    task.pos(),
                    180.0F
            ) != null;
            case STALL -> {
                Villager vendor = EntityTypes.VILLAGER.spawn(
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

    private static boolean isVisibleToPlayer(ServerLevel level, BlockPos pos) {
        double limit = 96.0 * 96.0;
        return level.players().stream().anyMatch(player ->
                player.distanceToSqr(
                        pos.getX() + 0.5,
                        pos.getY(),
                        pos.getZ() + 0.5
                ) <= limit
        );
    }

    private static List<String> guardRoles() {
        List<String> roles = new ArrayList<>();
        for (int side = 0; side < 4; side++) {
            for (int tower = 0; tower < 4; tower++) {
                roles.add("哨塔");
            }
            for (int patrol = 0; patrol < 6; patrol++) {
                roles.add("城墙巡逻");
            }
        }
        roles.addAll(List.of(
                "门卫", "门卫", "门卫", "门卫",
                "市场守卫", "市场守卫", "市场守卫",
                "市场守卫", "市场守卫", "市场守卫",
                "市场守卫", "市场守卫", "市场守卫", "市场守卫",
                "主干道巡逻", "主干道巡逻", "主干道巡逻",
                "主干道站岗", "主干道站岗", "主干道站岗",
                "支路巡逻", "支路巡逻", "支路巡逻", "支路巡逻",
                "支路巡逻", "支路巡逻", "支路巡逻", "支路巡逻"
        ));
        return roles;
    }

    static List<BlockPos> guardPositions(BlockPos floor) {
        List<BlockPos> positions = new ArrayList<>();
        for (int z : new int[]{-50, 50}) {
            for (int x : new int[]{-37, -18, 18, 37}) {
                positions.add(floor.offset(x, 9, z));
            }
            for (int x : new int[]{-28, -21, -5, 5, 21, 28}) {
                positions.add(floor.offset(x, 9, z));
            }
        }
        for (int x : new int[]{-50, 50}) {
            for (int z : new int[]{-37, -18, 18, 37}) {
                positions.add(floor.offset(x, 9, z));
            }
            for (int z : new int[]{-28, -21, -5, 5, 21, 28}) {
                positions.add(floor.offset(x, 9, z));
            }
        }
        positions.addAll(List.of(
                floor.offset(0, 1, -49),
                floor.offset(0, 1, -52),
                floor.offset(0, 1, 49),
                floor.offset(0, 1, 52),
                floor.offset(-9, 1, 10),
                floor.offset(9, 1, 10),
                floor.offset(-9, 1, -10),
                floor.offset(9, 1, -10),
                floor.offset(-4, 1, 14),
                floor.offset(4, 1, 14),
                floor.offset(-8, 1, 5),
                floor.offset(8, 1, 5),
                floor.offset(-8, 1, -5),
                floor.offset(8, 1, -5),
                floor.offset(0, 1, -40),
                floor.offset(0, 1, -25),
                floor.offset(0, 1, -10),
                floor.offset(0, 1, 10),
                floor.offset(0, 1, 25),
                floor.offset(0, 1, 40),
                floor.offset(-6, 1, -35),
                floor.offset(6, 1, -35),
                floor.offset(-6, 1, 35),
                floor.offset(6, 1, 35),
                floor.offset(-20, 1, -32),
                floor.offset(-20, 1, 32),
                floor.offset(20, 1, -32),
                floor.offset(20, 1, 32)
        ));
        return positions;
    }

    static void spawnGuards(ServerLevel level, BlockPos floor) {
        List<BlockPos> positions = guardPositions(floor);
        for (BlockPos position : positions) {
            if (position.getY() < floor.getY() + 4) {
                level.setBlockAndUpdate(
                        position.below(),
                        ModBlocks.MARKET_PEDESTAL.get().defaultBlockState()
                );
            }
        }
        List<String> roles = new ArrayList<>();
        for (int side = 0; side < 4; side++) {
            for (int tower = 0; tower < 4; tower++) {
                roles.add("哨塔");
            }
            for (int patrol = 0; patrol < 6; patrol++) {
                roles.add("城墙巡逻");
            }
        }
        roles.addAll(List.of(
                "门卫", "门卫", "门卫", "门卫",
                "市场守卫", "市场守卫", "市场守卫",
                "市场守卫", "市场守卫", "市场守卫",
                "市场守卫", "市场守卫", "市场守卫", "市场守卫",
                "主干道巡逻", "主干道巡逻", "主干道巡逻",
                "主干道站岗", "主干道站岗", "主干道站岗",
                "支路巡逻", "支路巡逻", "支路巡逻", "支路巡逻",
                "支路巡逻", "支路巡逻", "支路巡逻", "支路巡逻"
        ));
        for (int index = 0; index < positions.size(); index++) {
            MarketGuard.spawn(
                    level,
                    positions.get(index),
                    switch (roles.get(index)) {
                        case "门卫" -> 180.0F;
                        case "城墙巡逻", "主干道巡逻", "支路巡逻" -> 90.0F;
                        default -> 0.0F;
                    },
                    roles.get(index)
            );
        }
        int target = positions.size();
        var existing = level.getEntitiesOfClass(
                MarketGuard.class,
                new net.minecraft.world.phys.AABB(floor).inflate(96.0)
        );
        for (int index = target; index < existing.size(); index++) {
            existing.get(index).discard();
        }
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
}
