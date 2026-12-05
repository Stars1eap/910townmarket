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
import java.util.List;

final class MarketOutpostBuilder {
    private static final String[] ROOF_910 = {
            "111.1.111",
            "101.1.101",
            "111.1.101",
            "001.1.101",
            "111.1.111"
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
    private static final int[][] HOUSE_CENTERS = {
            {-28, -18}, {-28, 0}, {-28, 18},
            {28, -18}, {28, 0}, {28, 18}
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

    static BlockPos build(BlockPos floor, RandomSource random, Setter setter) {
        buildFoundation(floor, setter);
        buildPromenade(floor, setter);
        buildPavilion(floor, setter);
        buildMarketStalls(floor, setter);
        buildResidentialHouses(floor, setter);
        buildTownWalls(floor, setter);
        buildRoof(floor, setter);
        buildFlags(floor, setter);
        return floor.offset(0, 1, 3);
    }

    private static void buildFoundation(BlockPos floor, Setter setter) {
        for (int x = -33; x <= 33; x++) {
            for (int z = -27; z <= 27; z++) {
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
        for (int x = -34; x <= 34; x++) {
            for (int z = -28; z <= 28; z++) {
                if (Math.abs(x) == 34 || Math.abs(z) == 28) {
                    setter.set(
                            floor.offset(x, -1, z),
                            Blocks.POLISHED_BLACKSTONE.defaultBlockState()
                    );
                }
            }
        }
    }

    private static void buildPromenade(BlockPos floor, Setter setter) {
        for (int z = -26; z <= 27; z++) {
            for (int x = -5; x <= 5; x++) {
                setter.set(
                        floor.offset(x, 0, z),
                        Math.floorMod(x + z, 5) == 0
                                ? Blocks.GRAVEL.defaultBlockState()
                                : Blocks.COBBLESTONE.defaultBlockState()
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
        for (int x = -33; x <= 33; x++) {
            for (int z : new int[]{-24, -23, 24, 25}) {
                setter.set(
                        floor.offset(x, 0, z),
                        Math.floorMod(x + z, 4) == 0
                                ? Blocks.GRAVEL.defaultBlockState()
                                : Blocks.COARSE_DIRT.defaultBlockState()
                );
            }
            if (Math.floorMod(x, 6) == 0) {
                setter.set(
                        floor.offset(x, 0, -24),
                        Blocks.STONE_BRICKS.defaultBlockState()
                );
                setter.set(
                        floor.offset(x, 0, 24),
                        Blocks.STONE_BRICKS.defaultBlockState()
                );
            }
        }
        for (int x : new int[]{-12, -11, 11, 12}) {
            for (int z = -24; z <= 24; z++) {
                setter.set(
                        floor.offset(x, 0, z),
                        Math.floorMod(z, 3) == 0
                                ? Blocks.COBBLESTONE.defaultBlockState()
                                : Blocks.GRAVEL.defaultBlockState()
                );
            }
        }
        for (int[] planter : new int[][]{
                {-10, -14}, {10, -14}, {-10, 15}, {10, 15}
        }) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -1; z <= 1; z++) {
                    setter.set(
                            floor.offset(planter[0] + x, 1, planter[1] + z),
                            Blocks.DARK_OAK_FENCE.defaultBlockState()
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
        buildWatchtower(floor, -10, -25, setter);
        buildWatchtower(floor, 10, -25, setter);
    }

    private static void buildResidentialHouses(BlockPos floor, Setter setter) {
        for (int index = 0; index < HOUSE_CENTERS.length; index++) {
            int[] house = HOUSE_CENTERS[index];
            buildResidentialHouse(floor, house[0], house[1], index, setter);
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
                                ? Blocks.STONE_BRICKS.defaultBlockState()
                                : Blocks.COBBLESTONE.defaultBlockState());
                setter.set(floor.offset(x, 5, z),
                        Math.floorMod(x + z, 2) == 0
                                ? Blocks.DARK_OAK_SLAB.defaultBlockState()
                                : Blocks.DARK_OAK_PLANKS.defaultBlockState());
                if (Math.abs(x - centerX) <= 1) {
                    setter.set(floor.offset(x, 6, z),
                            Blocks.DARK_OAK_SLAB.defaultBlockState());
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
                            ? Blocks.STONE_BRICKS.defaultBlockState()
                            : timber
                            ? Blocks.DARK_OAK_PLANKS.defaultBlockState()
                            : Blocks.WOOL.white().defaultBlockState();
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
                            ? Blocks.WOOL.blue().defaultBlockState()
                            : Blocks.WOOL.black().defaultBlockState()
            );
        }
        for (int y = 5; y <= 7; y++) {
            setter.set(
                    floor.offset(centerX + 2, y, centerZ - 2),
                    Blocks.BRICKS.defaultBlockState()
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
                            Blocks.BOOKSHELF.defaultBlockState());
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
                        Blocks.BARREL.defaultBlockState());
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
        for (int x = -33; x <= 33; x++) {
            for (int z : new int[]{-27, 27}) {
                boolean gate = z == 27 && Math.abs(x) <= 5;
                if (gate) {
                    continue;
                }
                for (int y = 1; y <= 3; y++) {
                    setter.set(floor.offset(x, y, z),
                            Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                }
                if (Math.floorMod(x, 2) == 0) {
                    setter.set(floor.offset(x, 4, z),
                            Blocks.POLISHED_BLACKSTONE.defaultBlockState());
                }
            }
        }
        for (int z = -27; z <= 27; z++) {
            for (int x : new int[]{-33, 33}) {
                boolean gate = Math.abs(z) <= 3;
                if (gate) {
                    continue;
                }
                for (int y = 1; y <= 3; y++) {
                    setter.set(floor.offset(x, y, z),
                            Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                }
                if (Math.floorMod(z, 2) == 0) {
                    setter.set(floor.offset(x, 4, z),
                            Blocks.POLISHED_BLACKSTONE.defaultBlockState());
                }
            }
        }
        for (int[] gatePost : new int[][]{
                {-6, 27}, {6, 27}, {-33, -4}, {-33, 4}, {33, -4}, {33, 4}
        }) {
            for (int y = 1; y <= 4; y++) {
                setter.set(
                        floor.offset(gatePost[0], y, gatePost[1]),
                        Blocks.POLISHED_BLACKSTONE.defaultBlockState()
                );
            }
            setter.set(floor.offset(gatePost[0], 4, gatePost[1]),
                    ModBlocks.MARKET_BANNER.get().defaultBlockState());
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
                                    ? Blocks.DARK_OAK_PLANKS.defaultBlockState()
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
                                ? Blocks.WOOL.blue().defaultBlockState()
                                : Blocks.WOOL.black().defaultBlockState());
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
                Blocks.BARREL.defaultBlockState());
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
                        Blocks.BOOKSHELF.defaultBlockState());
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
            result.add(floor.offset(house[0], 4, house[1] + 2));
        }
        result.add(floor.offset(-6, 3, 18));
        result.add(floor.offset(6, 3, 18));
        result.add(floor.offset(-10, 5, 16));
        result.add(floor.offset(10, 5, 16));
        for (int[] gatePost : new int[][]{
                {-6, 27}, {6, 27}, {-33, -4}, {-33, 4}, {33, -4}, {33, 4}
        }) {
            result.add(floor.offset(gatePost[0], 4, gatePost[1]));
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
        for (int index = 0; index < HOUSE_CENTERS.length; index++) {
            int[] center = HOUSE_CENTERS[index];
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
        int[][] positions = {
                {-28, -18}, {-28, 0}, {-28, 18},
                {28, -18}, {28, 0}, {28, 18},
                {-9, 8}, {9, 8}, {-10, 21}, {10, 21}
        };
        List<String> names = List.of(
                "米拉 · 面包师",
                "老陶 · 修缮匠",
                "阿岚 · 织布人",
                "白榆 · 守夜人",
                "兰婶 · 街坊",
                "诺亚 · 少年",
                "小满 · 花匠",
                "伊恩 · 旅人",
                "鲁卡 · 搬运工",
                "晴姨 · 茶摊主"
        );
        for (int index = 0; index < positions.length; index++) {
            int[] position = positions[index];
            BlockPos spawnPos = floor.offset(position[0], 1, position[1]);
            boolean occupied = level.getEntitiesOfClass(
                    TownResident.class,
                    new net.minecraft.world.phys.AABB(spawnPos).inflate(2.5),
                    resident -> resident.entityTags().contains(
                            ResidentDialogueMenu.RESIDENT_TAG
                    )
            ).stream().findAny().isPresent();
            if (occupied) {
                continue;
            }
            TownResident.spawn(level, spawnPos, index, names.get(index));
        }
    }

    static List<BlockPos> guardPositions(BlockPos floor) {
        return List.of(
                floor.offset(-6, 1, 17),
                floor.offset(6, 1, 17),
                floor.offset(-24, 1, 10),
                floor.offset(24, 1, 10),
                floor.offset(-24, 1, -10),
                floor.offset(24, 1, -10),
                floor.offset(-10, 5, 17),
                floor.offset(10, 5, 17),
                floor.offset(-10, 5, -25),
                floor.offset(10, 5, -25),
                floor.offset(-20, 1, -24),
                floor.offset(0, 1, -24),
                floor.offset(20, 1, -24)
        );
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
        String[] roles = {
                "入口岗", "入口岗",
                "巡逻岗", "巡逻岗", "巡逻岗", "巡逻岗",
                "哨塔", "哨塔", "哨塔", "哨塔",
                "暗哨", "暗哨", "暗哨"
        };
        for (int index = 0; index < positions.size(); index++) {
            MarketGuard.spawn(
                    level,
                    positions.get(index),
                    switch (roles[index]) {
                        case "入口岗" -> 180.0F;
                        case "巡逻岗" -> 90.0F;
                        default -> 0.0F;
                    },
                    roles[index]
            );
        }
        int target = Math.min(
                16,
                5 + STALL_CENTERS.length / 2 + HOUSE_CENTERS.length / 2
        );
        var existing = level.getEntitiesOfClass(
                MarketGuard.class,
                new net.minecraft.world.phys.AABB(floor).inflate(96.0)
        );
        for (int index = target; index < existing.size(); index++) {
            existing.get(index).discard();
        }
    }

    @FunctionalInterface
    interface Setter {
        void set(BlockPos pos, BlockState state);
    }
}
