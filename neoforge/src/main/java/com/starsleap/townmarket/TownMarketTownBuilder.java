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
import net.minecraft.world.entity.Entity;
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
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Builds a large, deliberately asymmetric vanilla town. The generator uses
 * different footprints, roof heights, materials and facade treatments instead
 * of repeating one house template. Only market crates and stock chests are
 * retained as functional mod blocks.
 */
final class TownMarketTownBuilder {
    static final int CITY_EDGE = 240;
    static final int WALL_EDGE = 200;
    static final int CITY_CLEAR_RADIUS = 250;
    static final int MARKET_RADIUS = 48;
    static final int WALL_WALK_Y = 8;
    static final int WALL_FEET_Y = 9;
    private static final double WALL_BASE_RADIUS = 218.0;
    private static final int GATE_HALF_WIDTH = 14;
    private static final int RESERVE_RADIUS = 256;

    private static final int[][] STALL_CENTERS = {
            {-30, 60}, {-15, 66}, {0, 63}, {15, 66}, {30, 60},
            {-34, 79}, {-17, 85}, {0, 82}, {17, 85}, {34, 79},
            {-9, 99}, {9, 99}
    };
    private static final int[][] FUNCTION_CENTERS = {
            {104, -92}, {-80, 80}, {116, 104},
            {60, 150}, {-160, -100}, {165, 30}
    };
    private static final int[][] HOUSE_CENTERS = createHouseCenters();
    private static final int[][] HOUSE_CHEST_OFFSETS = {{-2, -1}, {2, -1}};
    private static final int[][] CHEST_POSITIONS = {{-28, 70}, {28, 70}};
    private static final Direction[] HOUSE_FACINGS = {
            Direction.SOUTH, Direction.SOUTH, Direction.EAST, Direction.WEST,
            Direction.SOUTH, Direction.NORTH, Direction.NORTH, Direction.EAST,
            Direction.WEST, Direction.NORTH
    };
    private static final BuildingLot[] AUXILIARY_LOTS = {};
    private static final Identifier CENTRAL_TRADING_HALL =
            templateId("imported/trading_hall");
    private static final ImportedLot[] IMPORTED_LOTS = {
            imported("medieval_grand_warehouse", 118, 20, Direction.WEST),
            imported("medieval_bakery", -62, -50, Direction.EAST),
            imported("medieval_bridge", 0, 225, Direction.SOUTH),
            imported("medieval_residential", -168, -70, Direction.EAST),
            imported("medieval_field_cottage", -165, 40, Direction.EAST),
            imported("sculk_temple", -230, 140, Direction.SOUTH),
            imported("warehouse_forge", 160, 80, Direction.WEST),
            imported("leviathan_lighthouse", -227, -90, Direction.SOUTH),
            imported("watchtower_cottage", -180, -235, Direction.SOUTH),
            imported("crying_creeper_temple", 225, 140, Direction.WEST),
            imported("hearth_cottage", -110, -115, Direction.SOUTH),
            imported("grand_medieval_tavern", -115, 130, Direction.SOUTH),
            imported("grand_guild_warehouse", 150, -95, Direction.EAST),
            imported("sakura_cottage", -50, 165, Direction.SOUTH),
            imported("cherry_pond", -20, 160, Direction.SOUTH),
            imported("bandel_tavern", 85, 110, Direction.WEST),
            imported("stone_brick_clocktower", 85, -25, Direction.SOUTH),
            imported("azure_house", 50, -124, Direction.SOUTH),
            imported("azure_cherry_manor", -150, -5, Direction.SOUTH),
            imported("barrel_cabin", -55, 15, Direction.EAST),
            imported("airship_station_tower", 215, -155, Direction.SOUTH),
            imported("airship_short_wing", 215, -215, Direction.SOUTH, 24)
    };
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
            "城镇管家 · 赛琳",
            "面包师 · 莉亚",
            "园丁 · 阿芙拉",
            "飞艇管理员 · 伊森",
            "市政书记 · 诺埃尔"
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
        buildCentralMarket(city, random);
        buildCivicDistrict(city, random);
        buildResidentialDistrict(city, random);
        buildAuxiliaryTownhouses(city, random);
        buildImportedDistrict(city, random);
        buildPrimaryRoadNetwork(city, random);
        placeRoadJunctionPlazas(city, random);
        placeOrganicBuildings(city, random);
        connectBuildingFrontages(city);
        buildStreetFurniture(city, random);
        buildFortifications(city);
        buildNaturalEdge(city, random);
        buildCrestAndSkyline(city);
        buildStructuredLandscaping(city, random);
        return floor.offset(0, 1, -10);
    }

    static List<Identifier> templateIds() {
        List<Identifier> ids = new ArrayList<>();
        ids.add(CENTRAL_TRADING_HALL);
        ids.add(MARKET_FOUNTAIN);
        ids.add(MARKET_CANOPY);
        ids.addAll(HOUSE_TEMPLATE_IDS);
        ids.addAll(CIVIC_TEMPLATE_IDS);
        ids.addAll(STALL_TEMPLATE_IDS);
        for (ImportedLot lot : IMPORTED_LOTS) {
            ids.add(lot.template());
        }
        return List.copyOf(ids);
    }

    private static void buildBase(Builder city) {
        /*
         * Do not paint or excavate a city-sized disc. Roads, building pads and
         * fortifications prepare only the cells they actually occupy. The
         * terrain between them remains the generated landscape, which keeps
         * the town from looking like a circular engineering platform.
         */
        city.elevation = 0;
        city.flatSite = false;
    }

    private static void buildPrimaryRoadNetwork(
            Builder city,
            RandomSource random
    ) {
        int northGate = northGateZ();
        int southGate = southGateZ();
        int seed = random.nextInt();
        RandomSource branches = RandomSource.create(seed ^ 0x910910L);
        growConnectorRoad(city, 0, -CITY_EDGE + 10,
                0, northGate + 8, 5, branches);
        growConnectorRoad(city, 0, northGate + 8,
                0, -54, 5, branches);
        growConnectorRoad(city, 0, CITY_EDGE - 10,
                0, southGate - 8, 5, branches);
        growConnectorRoad(city, 0, southGate - 8,
                0, 52, 5, branches);
        for (int index = 0; index < 6; index++) {
            double heading = index * Math.PI / 3.0
                    + (branches.nextDouble() - 0.5) * 0.35;
            growRoadBranch(city, 0, 0, heading, 4, 3, branches);
        }
        placeRoadLanterns(city);
    }

    private static void growConnectorRoad(
            Builder city,
            int startX,
            int startZ,
            int targetX,
            int targetZ,
            int width,
            RandomSource random
    ) {
        int x = startX;
        int z = startZ;
        int safety = 128;
        while (Math.hypot(targetX - x, targetZ - z) > 5.0 && safety-- > 0) {
            double base = Math.atan2(targetZ - z, targetX - x);
            double angle = base + (random.nextDouble() - 0.5) * 0.36;
            int step = Math.min(
                    8,
                    Math.max(3, (int) Math.round(
                            Math.hypot(targetX - x, targetZ - z)
                    ))
            );
            int nextX = x + (int) Math.round(Math.cos(angle) * step);
            int nextZ = z + (int) Math.round(Math.sin(angle) * step);
            if (!city.insideOrganicBase(nextX, nextZ, 7)) {
                break;
            }
            paveCurve(city, x, z, nextX, nextZ, width,
                    x * 31 + z * 17 + safety, PathStyle.MAIN);
            x = nextX;
            z = nextZ;
        }
        paveCurve(city, x, z, targetX, targetZ, width,
                targetX * 17 + targetZ * 13, PathStyle.MAIN);
    }

    private static void growRoadBranch(
            Builder city,
            int startX,
            int startZ,
            double heading,
            int depth,
            int width,
            RandomSource random
    ) {
        if (depth <= 0) {
            return;
        }
        int x = startX;
        int z = startZ;
        double angle = heading;
        int segments = 3 + random.nextInt(4);
        for (int segment = 0; segment < segments; segment++) {
            angle += (random.nextDouble() - 0.5) * 0.42;
            int step = 7 + random.nextInt(7);
            int nextX = x + (int) Math.round(Math.cos(angle) * step);
            int nextZ = z + (int) Math.round(Math.sin(angle) * step);
            if (!city.insideOrganicBase(nextX, nextZ, 8)) {
                angle += Math.PI * 0.65;
                nextX = x + (int) Math.round(Math.cos(angle) * step);
                nextZ = z + (int) Math.round(Math.sin(angle) * step);
            }
            if (!city.insideOrganicBase(nextX, nextZ, 8)) {
                break;
            }
            paveCurve(city, x, z, nextX, nextZ, width,
                    910 + segment * 17 + depth * 31, PathStyle.ALLEY);
            x = nextX;
            z = nextZ;
            if (random.nextFloat() < 0.22F) {
                double branchAngle = angle + (random.nextBoolean() ? 0.9 : -0.9);
                growRoadBranch(city, x, z, branchAngle, depth - 1,
                        Math.max(2, width - 1), random);
            }
        }
        if (random.nextFloat() < 0.35F) {
            growRoadBranch(city, x, z, heading + (random.nextDouble() - 0.5),
                    depth - 1, width, random);
        }
    }

    private static void placeOrganicBuildings(
            Builder city,
            RandomSource random
    ) {
        List<int[]> roadCells = city.roadCells();
        int placed = 0;
        int layoutSeed = random.nextInt();
        for (int index = 0; index < roadCells.size() && placed < 84; index++) {
            int[] point = roadCells.get(index);
            if (!city.nearChunk(point[0], point[1], 48)) {
                continue;
            }
            RandomSource local = RandomSource.create(
                    layoutSeed
                            ^ ((long) point[0] << 32)
                            ^ (point[1] & 0xFFFFFFFFL)
            );
            if (city.isRoadJunction(point[0], point[1])) {
                continue;
            }
            int[] tangent = city.roadTangent(point[0], point[1]);
            if (tangent == null) {
                continue;
            }
            double radial = Math.hypot(point[0], point[1]);
            float density = 0.40F
                    + (float) Math.max(0.0, 1.0 - radial / 235.0) * 0.50F;
            int[] normalA = {-tangent[1], tangent[0]};
            int[] normalB = {tangent[1], -tangent[0]};
            for (int[] normal : new int[][]{normalA, normalB}) {
                if (local.nextFloat() > density) {
                    continue;
                }
                Identifier template = weightedInfillTemplate(local);
                if (placeRoadsideTemplate(
                        city,
                        template,
                        point[0],
                        point[1],
                        tangent[0],
                        tangent[1],
                        normal[0],
                        normal[1],
                        local
                )) {
                    placed++;
                }
            }
        }
    }

    private static void placeRoadJunctionPlazas(
            Builder city,
            RandomSource random
    ) {
        List<int[]> roads = city.roadCells();
        int plazaIndex = 0;
        int layoutSeed = random.nextInt();
        for (int index = 0; index < roads.size(); index += 11) {
            int[] point = roads.get(index);
            if (!city.nearChunk(point[0], point[1], 12)) {
                continue;
            }
            RandomSource local = RandomSource.create(
                    layoutSeed
                            ^ ((long) point[0] << 32)
                            ^ (point[1] & 0xFFFFFFFFL)
                            ^ 0x910L
            );
            if (!city.isRoadJunction(point[0], point[1])
                    || local.nextFloat() > 0.28F) {
                continue;
            }
            int radius = 2 + local.nextInt(2);
            city.clearGround(point[0] - radius, point[0] + radius,
                    1, 4, point[1] - radius, point[1] + radius);
            for (int x = point[0] - radius; x <= point[0] + radius; x++) {
                for (int z = point[1] - radius; z <= point[1] + radius; z++) {
                    int hash = pathHash(x, z, 910 + plazaIndex);
                    city.setGround(x, 0, z,
                            hash < 35
                                    ? Blocks.ANDESITE.defaultBlockState()
                                    : hash < 52
                                    ? Blocks.POLISHED_ANDESITE.defaultBlockState()
                                    : Blocks.STONE_BRICKS.defaultBlockState());
                }
            }
            city.setGround(point[0], 1, point[1],
                    Blocks.STONE_BRICK_WALL.defaultBlockState());
            city.setGround(point[0], 2, point[1],
                    Blocks.WATER_CAULDRON.defaultBlockState());
            city.setGround(point[0] - radius, 1, point[1],
                    Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
            city.setGround(point[0] + radius, 1, point[1],
                    Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
            city.setGround(point[0], 1, point[1] - radius,
                    Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
            city.setGround(point[0], 1, point[1] + radius,
                    Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
            city.markRoad(point[0] - radius, point[0] + radius,
                    point[1] - radius, point[1] + radius);
            plazaIndex++;
        }
    }

    private static Identifier weightedInfillTemplate(RandomSource random) {
        int roll = random.nextInt(100);
        if (roll < 70) {
            return HOUSE_TEMPLATE_IDS.get(random.nextInt(HOUSE_TEMPLATE_IDS.size()));
        }
        if (roll < 80) {
            return CIVIC_TEMPLATE_IDS.get(0);
        }
        if (roll < 85) {
            return CIVIC_TEMPLATE_IDS.get(3);
        }
        int[] others = {1, 2, 4, 5};
        return CIVIC_TEMPLATE_IDS.get(others[random.nextInt(others.length)]);
    }

    private static boolean placeRoadsideTemplate(
            Builder city,
            Identifier template,
            int roadX,
            int roadZ,
            int tangentX,
            int tangentZ,
            int normalX,
            int normalZ,
            RandomSource random
    ) {
        Vec3i size = city.templatePlacer == null
                ? null
                : city.templatePlacer.size(template);
        if (size == null) {
            return false;
        }
        double roadFacing = Math.atan2(normalX, -normalZ);
        float microRotation = (random.nextFloat() - 0.5F) * 20.0F;
        // Vanilla structure templates are quantized to 90-degree rotations.
        // Preserve the requested micro-angle as a one-block facade skew/setback
        // instead of rotating the voxel grid and making block states invalid.
        Direction facing = Direction.fromYRot(
                Math.toDegrees(roadFacing) + microRotation
        );
        int frontHalf = Math.max(3, size.getZ() / 2);
        // face-to-road gap stays between one and three blocks, while the
        // exact setback is still randomized for an uneven street frontage.
        int distance = frontHalf + 3 + random.nextInt(3) - 1;
        int centerX = roadX + normalX * distance;
        int centerZ = roadZ + normalZ * distance;
        if (!city.insideOrganicBase(centerX, centerZ, 14)) {
            return false;
        }
        int skew = Math.round(microRotation / 10.0F);
        centerX += tangentX * skew;
        centerZ += tangentZ * skew;

        Rotation rotation = rotationFor(facing);
        boolean quarterTurn = rotation == Rotation.CLOCKWISE_90
                || rotation == Rotation.COUNTERCLOCKWISE_90;
        int footprintWidth = quarterTurn ? size.getZ() : size.getX();
        int footprintDepth = quarterTurn ? size.getX() : size.getZ();
        BoundingBox desired = new BoundingBox(
                centerX - footprintWidth / 2,
                0,
                centerZ - footprintDepth / 2,
                centerX + (footprintWidth - 1) / 2,
                Math.max(1, size.getY() - 1),
                centerZ + (footprintDepth - 1) / 2
        );
        BoundingBox nearby = nearestOf(
                desired,
                city.getExistingBuildings(),
                3
        );
        if (nearby != null && random.nextFloat() < 0.50F) {
            int gapX = Math.max(
                    desired.minX() - nearby.maxX() - 1,
                    nearby.minX() - desired.maxX() - 1
            );
            int gapZ = Math.max(
                    desired.minZ() - nearby.maxZ() - 1,
                    nearby.minZ() - desired.maxZ() - 1
            );
            if (gapZ <= 2 && desired.maxX() < nearby.minX()) {
                centerX += nearby.minX() - desired.maxX() - 1;
            } else if (gapZ <= 2 && desired.minX() > nearby.maxX()) {
                centerX -= desired.minX() - nearby.maxX() - 1;
            } else if (gapX <= 2 && desired.maxZ() < nearby.minZ()) {
                centerZ += nearby.minZ() - desired.maxZ() - 1;
            } else if (gapX <= 2 && desired.minZ() > nearby.maxZ()) {
                centerZ -= desired.minZ() - nearby.maxZ() - 1;
            }
        }
        boolean placed = placeTemplateBuilding(
                city,
                template,
                centerX,
                centerZ,
                facing,
                random,
                34,
                0
        );
        if (!placed) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if ((dx == 0 && dz == 0)
                            || Math.abs(dx) + Math.abs(dz) > 2) {
                        continue;
                    }
                    if (placeTemplateBuilding(
                            city,
                            template,
                            centerX + dx,
                            centerZ + dz,
                            facing,
                            random,
                            34,
                            0
                    )) {
                        centerX += dx;
                        centerZ += dz;
                        placed = true;
                        break;
                    }
                }
                if (placed) {
                    break;
                }
            }
        }
        if (placed && nearby != null && random.nextFloat() < 0.30F) {
            int gapX = Math.max(
                    desired.minX() - nearby.maxX() - 1,
                    nearby.minX() - desired.maxX() - 1
            );
            int gapZ = Math.max(
                    desired.minZ() - nearby.maxZ() - 1,
                    nearby.minZ() - desired.maxZ() - 1
            );
            int gapXPos = gapX >= 0
                    ? (Math.min(desired.maxX(), nearby.maxX())
                    + Math.max(desired.minX(), nearby.minX())) / 2
                    : centerX;
            int gapZPos = gapZ >= 0
                    ? (Math.min(desired.maxZ(), nearby.maxZ())
                    + Math.max(desired.minZ(), nearby.minZ())) / 2
                    : centerZ;
            placeConnectorProp(city, gapXPos, gapZPos, random);
        }
        return placed;
    }

    private static BoundingBox nearestOf(
            BoundingBox candidate,
            List<BoundingBox> existingBuildings,
            int maxGap
    ) {
        BoundingBox nearest = null;
        double best = Double.MAX_VALUE;
        for (BoundingBox existing : existingBuildings) {
            int dx = Math.max(
                    0,
                    Math.max(
                            existing.minX() - candidate.maxX() - 1,
                            candidate.minX() - existing.maxX() - 1
                    )
            );
            int dz = Math.max(
                    0,
                    Math.max(
                            existing.minZ() - candidate.maxZ() - 1,
                            candidate.minZ() - existing.maxZ() - 1
                    )
            );
            double distance = Math.hypot(dx, dz);
            if (distance <= maxGap && distance < best) {
                best = distance;
                nearest = existing;
            }
        }
        return nearest;
    }

    private static void placeConnectorProp(
            Builder city,
            int x,
            int z,
            RandomSource random
    ) {
        if (!city.canDecorateGap(x, z)) {
            return;
        }
        switch (random.nextInt(6)) {
            case 0 -> {
                city.setGround(x, 1, z, Blocks.OAK_FENCE.defaultBlockState());
                city.setGround(x, 2, z, Blocks.LANTERN.defaultBlockState());
            }
            case 1 -> {
                city.setGround(x, 1, z, Blocks.POTTED_POPPY.defaultBlockState());
            }
            case 2 -> {
                city.setGround(x, 1, z, Blocks.BARREL.defaultBlockState());
                if (random.nextBoolean()) {
                    city.setGround(x, 2, z, Blocks.HAY_BLOCK.defaultBlockState());
                }
            }
            case 3 -> {
                city.setGround(x, 1, z, Blocks.CAMPFIRE.defaultBlockState());
            }
            case 4 -> {
                city.setGround(x, 1, z,
                        Blocks.DARK_OAK_STAIRS.defaultBlockState()
                                .setValue(StairBlock.FACING,
                                        Direction.fromYRot(random.nextInt(4) * 90.0))
                                .setValue(StairBlock.HALF, Half.BOTTOM));
            }
            default -> {
                city.setGround(x - 1, 2, z, Blocks.TRIPWIRE.defaultBlockState());
                city.setGround(x, 2, z, Blocks.TRIPWIRE.defaultBlockState());
                city.setGround(x + 1, 2, z, Blocks.TRIPWIRE.defaultBlockState());
                city.setGround(x + 1, 1, z, Blocks.OAK_FENCE.defaultBlockState());
            }
        }
        city.reserve(x, x, z, z);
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
                if (!city.canPaintRoad(x, x, z, z)) {
                    continue;
                }
                city.fillGround(x, x, -2, -1, z, z,
                        hash < 24
                                ? Blocks.GRAVEL.defaultBlockState()
                                : Blocks.COBBLESTONE.defaultBlockState());
                city.clearGround(x, x, 1, 14, z, z);
                city.setGround(x, 0, z, pathBlock(style, hash));
                if (distance == radius && hash > 82) {
                    city.setGround(x, 1, z, Blocks.STONE_BRICK_SLAB.defaultBlockState());
                }
                city.markRoad(x, x, z, z);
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
        for (int coordinate = -184; coordinate <= 184; coordinate += 23) {
            if (Math.abs(coordinate) < 8) {
                continue;
            }
            for (int[] point : new int[][]{
                    {coordinate, -11}, {coordinate, 11},
                    {-11, coordinate}, {11, coordinate}
            }) {
                if (Math.abs(point[0]) < 9 && Math.abs(point[1]) < 9
                        || !city.canReserve(point[0], point[0], point[1], point[1])) {
                    continue;
                }
                city.setGround(point[0], 1, point[1],
                        Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                city.setGround(point[0], 2, point[1],
                        Blocks.SPRUCE_FENCE.defaultBlockState());
                city.setGround(point[0], 3, point[1],
                        Blocks.LANTERN.defaultBlockState());
                city.reserve(point[0], point[0], point[1], point[1]);
            }
        }
    }

    private static void paveRoad(Builder city, int x1, int x2, int z1, int z2) {
        city.clearGround(x1, x2, 1, 7, z1, z2);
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
                city.markRoad(x, x, z, z);
            }
        }
    }

    private static void buildCentralMarket(Builder city, RandomSource random) {
        city.useGroundAt(-24, 24, -44, 44);
        placeTemplateBuilding(
                city,
                CENTRAL_TRADING_HALL,
                0,
                0,
                Direction.SOUTH,
                random,
                74
        );

        // The main hall is the centerpiece. The trade stalls occupy a broad,
        // slightly fan-shaped forecourt rather than replacing the hall with a
        // decorative fountain.
        city.clear(-42, 42, 1, 8, 47, 106);
        for (int x = -42; x <= 42; x++) {
            for (int z = 47; z <= 106; z++) {
                int fan = Math.abs(x) + Math.max(0, z - 72) / 4;
                BlockState paving = fan > 49
                        ? Blocks.POLISHED_ANDESITE.defaultBlockState()
                        : marketPaving(x, z);
                city.set(x, 0, z, paving);
            }
        }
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
        city.markRoad(-42, 42, 47, 106);
        for (int[] chest : CHEST_POSITIONS) {
            city.set(
                    chest[0],
                    1,
                    chest[1],
                    ModBlocks.MARKET_STOCK_CHEST.get().defaultBlockState()
                            .setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH)
            );
        }
        for (int[] point : new int[][]{
                {-38, 52}, {38, 52}, {-38, 102}, {38, 102}
        }) {
            city.set(point[0], 1, point[1],
                    Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
            city.set(point[0], 2, point[1],
                    Blocks.SPRUCE_FENCE.defaultBlockState());
            city.set(point[0], 3, point[1],
                    ModBlocks.MARKET_BANNER.get().defaultBlockState());
        }
    }

    private static void buildCentralFountain(Builder city) {
        for (int x = -22; x <= 22; x++) {
            for (int z = -22; z <= 22; z++) {
                int distanceSqr = x * x + z * z;
                if (distanceSqr > 22 * 22) {
                    continue;
                }
                BlockState base = Math.floorMod(x * 5 + z * 7, 11) == 0
                        ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState()
                        : Blocks.POLISHED_ANDESITE.defaultBlockState();
                city.set(x, 0, z, base);
                if (distanceSqr >= 16 * 16 && distanceSqr <= 21 * 21) {
                    city.set(x, 1, z,
                            distanceSqr >= 19 * 19
                                    ? Blocks.STONE_BRICK_SLAB.defaultBlockState()
                                    : Blocks.STONE_BRICK_WALL.defaultBlockState());
                } else if (distanceSqr < 14 * 14) {
                    city.set(x, 1, z, Blocks.WATER.defaultBlockState());
                }
            }
        }
        city.fill(-4, 4, 1, 8, -4, 4,
                Blocks.DEEPSLATE_BRICKS.defaultBlockState());
        city.fill(-6, 6, 9, 9, -6, 6,
                Blocks.STONE_BRICK_SLAB.defaultBlockState());
        city.fill(-3, 3, 10, 13, -3, 3,
                Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        city.fill(-5, 5, 14, 14, -5, 5,
                Blocks.DARK_OAK_SLAB.defaultBlockState());
        city.set(0, 15, 0, Blocks.LODESTONE.defaultBlockState());
        city.set(0, 16, 0, Blocks.GOLD_BLOCK.defaultBlockState());
        city.set(0, 17, 0, Blocks.LANTERN.defaultBlockState());
        for (int[] point : new int[][]{
                {-4, 0}, {4, 0}, {0, -4}, {0, 4}
        }) {
            city.set(point[0], 10, point[1],
                    Blocks.STONE_BRICK_WALL.defaultBlockState());
            city.set(point[0], 11, point[1], Blocks.LANTERN.defaultBlockState());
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
        if (!city.intersectsChunk(
                x1 - 1,
                x1 + width,
                z1 - 1,
                z1 + depth
        )) {
            return false;
        }
        city.reserve(x1 - 1, x1 + width, z1 - 1, z1 + depth);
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
            int templateIndex = Math.floorMod(
                    index * 5 + index / 3,
                    HOUSE_TEMPLATE_IDS.size()
            );
            placeTemplateBuilding(
                    city,
                    HOUSE_TEMPLATE_IDS.get(templateIndex),
                    center[0],
                    center[1],
                    HOUSE_FACINGS[index % HOUSE_FACINGS.length],
                    random,
                    22
            );
        }
    }

    private static void buildAuxiliaryTownhouses(
            Builder city,
            RandomSource random
    ) {
        for (int index = 0; index < AUXILIARY_LOTS.length; index++) {
            BuildingLot lot = AUXILIARY_LOTS[index];
            Identifier template = HOUSE_TEMPLATE_IDS.get(
                    Math.floorMod(lot.templateIndex(), HOUSE_TEMPLATE_IDS.size())
            );
            placeTemplateBuilding(
                    city,
                    template,
                    lot.x(),
                    lot.z(),
                    lot.facing(),
                    random,
                    20
            );
        }
    }

    private static void buildImportedDistrict(
            Builder city,
            RandomSource random
    ) {
        for (ImportedLot lot : IMPORTED_LOTS) {
            if (lot.yOffset() > 0) {
                placeFloatingTemplate(
                        city,
                        lot.template(),
                        lot.x(),
                        lot.z(),
                        lot.facing(),
                        lot.yOffset(),
                        random
                );
            } else {
                placeTemplateBuilding(
                        city,
                        lot.template(),
                        lot.x(),
                        lot.z(),
                        lot.facing(),
                        random,
                        110
                );
            }
        }
    }

    private static void connectBuildingFrontages(Builder city) {
        for (int index = 0; index < HOUSE_CENTERS.length; index++) {
            int[] center = HOUSE_CENTERS[index];
            connectTemplateFrontage(
                    city,
                    HOUSE_TEMPLATE_IDS.get(Math.floorMod(
                            index * 5 + index / 3,
                            HOUSE_TEMPLATE_IDS.size()
                    )),
                    center[0],
                    center[1],
                    HOUSE_FACINGS[index % HOUSE_FACINGS.length]
            );
        }
        for (int index = 0; index < FUNCTION_CENTERS.length; index++) {
            int[] center = FUNCTION_CENTERS[index];
            Direction facing = facingTowardCenter(center[0], center[1]);
            connectTemplateFrontage(
                    city,
                    CIVIC_TEMPLATE_IDS.get(index),
                    center[0],
                    center[1],
                    facing
            );
        }
        connectTemplateFrontage(
                city,
                CENTRAL_TRADING_HALL,
                0,
                0,
                Direction.SOUTH
        );
        for (ImportedLot lot : IMPORTED_LOTS) {
            if (lot.yOffset() > 0) {
                continue;
            }
            connectTemplateFrontage(
                    city,
                    lot.template(),
                    lot.x(),
                    lot.z(),
                    lot.facing()
            );
        }
    }

    private static void connectTemplateFrontage(
            Builder city,
            Identifier templateId,
            int cx,
            int cz,
            Direction facing
    ) {
        Vec3i size = city.templatePlacer == null
                ? null
                : city.templatePlacer.size(templateId);
        if (size == null) {
            return;
        }
        boolean quarterTurn = facing.getAxis() == Direction.Axis.X;
        int along = quarterTurn ? size.getX() : size.getZ();
        int offset = along / 2 + 6;
        int startX = cx + facing.getStepX() * offset;
        int startZ = cz + facing.getStepZ() * offset;
        if (!city.nearChunk(startX, startZ, 190)) {
            return;
        }
        city.connectToRoad(startX, startZ, 170);
    }

    private static void connectFrontage(
            Builder city,
            int cx,
            int cz,
            Direction facing
    ) {
        city.connectToRoad(
                cx + facing.getStepX() * 12,
                cz + facing.getStepZ() * 12,
                120
        );
    }

    private static void buildMarketForecourtBanners(
            Builder city
    ) {
        for (int[] point : new int[][]{
                {-39, 50}, {39, 50}, {-39, 104}, {39, 104}
        }) {
            city.set(point[0], 4, point[1],
                    ModBlocks.MARKET_BANNER.get().defaultBlockState());
        }
    }

    private static void buildStreetFurniture(Builder city, RandomSource random) {
        for (int z = -180; z <= 180; z += 29) {
            for (int x : new int[]{-10, 10}) {
                if (!city.canReserve(x, x, z, z)) {
                    continue;
                }
                city.setGround(x, 1, z,
                        Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                city.setGround(x, 2, z,
                        Blocks.SPRUCE_FENCE.defaultBlockState());
                city.setGround(x, 3, z, Blocks.LANTERN.defaultBlockState());
                city.reserve(x, x, z, z);
                if (Math.floorMod(z, 3) == 0) {
                    city.setGround(x, 1, z + 2,
                            Blocks.DARK_OAK_STAIRS.defaultBlockState()
                                    .setValue(StairBlock.FACING,
                                            x < 0 ? Direction.WEST : Direction.EAST));
                }
            }
        }
        for (int x = -180; x <= 180; x += 31) {
            for (int z : new int[]{-8, 8}) {
                if (!city.canReserve(x, x, z, z)) {
                    continue;
                }
                city.setGround(x, 1, z,
                        Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                city.setGround(x, 2, z,
                        Blocks.SPRUCE_FENCE.defaultBlockState());
                city.setGround(x, 3, z, Blocks.LANTERN.defaultBlockState());
                city.reserve(x, x, z, z);
            }
        }
        for (int[] point : new int[][]{
                {-34, -34}, {34, -34}, {-34, 34}, {34, 34}
        }) {
            if (!city.canReserve(point[0] - 1, point[0] + 1,
                    point[1] - 1, point[1] + 1)) {
                continue;
            }
            city.fill(point[0] - 1, point[0] + 1, 0, 0,
                    point[1] - 1, point[1] + 1,
                    Blocks.POLISHED_ANDESITE.defaultBlockState());
            city.set(point[0], 1, point[1],
                    flower(random).defaultBlockState());
            city.reserve(point[0] - 1, point[0] + 1,
                    point[1] - 1, point[1] + 1);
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
        return placeTemplateBuilding(
                city,
                id,
                centerX,
                centerZ,
                facing,
                random,
                clearHeight,
                1
        );
    }

    private static boolean placeTemplateBuilding(
            Builder city,
            Identifier id,
            int centerX,
            int centerZ,
            Direction facing,
            RandomSource random,
            int clearHeight,
            int spacing
    ) {
        if (city.templatePlacer == null) {
            return false;
        }
        Vec3i size = city.templatePlacer.size(id);
        if (size == null || size.getX() <= 0 || size.getZ() <= 0) {
            TownMarketMod.LOGGER.error(
                    "Missing preloaded 910 structure template size for {}",
                    id
            );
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
        if (!city.intersectsChunk(
                x1 - spacing,
                x2 + spacing,
                z1 - spacing,
                z2 + spacing
        )) {
            return false;
        }
        if (!city.canReserve(
                x1 - spacing,
                x2 + spacing,
                z1 - spacing,
                z2 + spacing
        )) {
            return false;
        }
        city.reserve(
                x1 - spacing,
                x2 + spacing,
                z1 - spacing,
                z2 + spacing
        );
        int top = city.maxGround(x1, x2, z1, z2);
        city.prepareFootprint(x1, x2, z1, z2, top, clearHeight);
        BlockPos origin = city.floor.offset(x1, top, z1);
        boolean placed = city.templatePlacer.place(
                id,
                origin,
                rotation,
                city.bounds,
                RandomSource.create(
                        city.floor.asLong()
                                ^ origin.asLong()
                                ^ id.hashCode()
                )
        );
        if (placed) {
            city.registerBuilding(new BoundingBox(
                    x1,
                    0,
                    z1,
                    x2,
                    Math.max(1, size.getY() - 1),
                    z2
            ));
            placeTemplateBanner(city, facing, x1, x2, z1, z2);
        }
        return placed;
    }

    private static boolean placeFloatingTemplate(
            Builder city,
            Identifier id,
            int centerX,
            int centerZ,
            Direction facing,
            int yOffset,
            RandomSource random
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
        if (!city.intersectsChunk(x1 - 2, x2 + 2, z1 - 2, z2 + 2)) {
            return false;
        }
        if (!city.canReserve(x1 - 2, x2 + 2, z1 - 2, z2 + 2)) {
            return false;
        }
        city.resetElevation();
        city.reserve(x1 - 2, x2 + 2, z1 - 2, z2 + 2);
        city.clear(x1 - 1, x2 + 1, yOffset - 2,
                yOffset + size.getY() + 4, z1 - 1, z2 + 1);
        boolean placed = city.templatePlacer.place(
                id,
                city.floor.offset(x1, yOffset, z1),
                rotation,
                city.bounds,
                RandomSource.create(
                        city.floor.asLong()
                                ^ new BlockPos(x1, yOffset, z1).asLong()
                                ^ id.hashCode()
                )
        );
        if (placed) {
            city.registerBuilding(new BoundingBox(
                    x1,
                    yOffset,
                    z1,
                    x2,
                    yOffset + size.getY() - 1,
                    z2
            ));
        }
        return placed;
    }

    private static void placeTemplateBanner(
            Builder city,
            Direction facing,
            int x1,
            int x2,
            int z1,
            int z2
    ) {
        int x;
        int z;
        if (facing == Direction.EAST) {
            x = x2 + 1;
            z = (z1 + z2) / 2;
        } else if (facing == Direction.WEST) {
            x = x1 - 1;
            z = (z1 + z2) / 2;
        } else if (facing == Direction.SOUTH) {
            x = (x1 + x2) / 2;
            z = z2 + 1;
        } else {
            x = (x1 + x2) / 2;
            z = z1 - 1;
        }
        city.setGround(x, 1, z,
                Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
        city.setGround(x, 2, z,
                Blocks.SPRUCE_FENCE.defaultBlockState());
        city.setGround(x, 3, z,
                Blocks.SPRUCE_FENCE.defaultBlockState());
        city.setGround(x, 4, z,
                ModBlocks.MARKET_BANNER.get().defaultBlockState());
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
        buildOrganicWall(city);
        for (double degrees : new double[]{
                0.0, 34.0, 64.0, 116.0, 146.0, 180.0,
                214.0, 244.0, 296.0, 326.0
        }) {
            double radians = Math.toRadians(degrees);
            int radius = (int) Math.round(wallRadiusAt(radians));
            int x = (int) Math.round(Math.cos(radians) * radius);
            int z = (int) Math.round(Math.sin(radians) * radius);
            buildCityWallTower(city, x, z);
        }
        buildMainGatehouse(city, northGateZ());
        buildMainGatehouse(city, southGateZ());
    }

    private static void buildOrganicWall(Builder city) {
        int sample = 0;
        for (double angle = 0.0; angle < Math.PI * 2.0; angle += 0.20) {
            double radius = wallRadiusAt(angle);
            int x = (int) Math.round(Math.cos(angle) * radius);
            int z = (int) Math.round(Math.sin(angle) * radius);
            if (isGateOpening(x, z)) {
                sample++;
                continue;
            }
            double inwardX = -Math.cos(angle);
            double inwardZ = -Math.sin(angle);
            for (int depth = 0; depth < 2; depth++) {
                int bx = (int) Math.round(x + inwardX * depth);
                int bz = (int) Math.round(z + inwardZ * depth);
                for (int y = -1; y <= 7; y++) {
                    BlockState state = y <= 1
                            ? Blocks.COBBLED_DEEPSLATE.defaultBlockState()
                            : y == 4
                            ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState()
                            : Math.floorMod(sample + depth * 7 + y, 19) == 0
                            ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                            : Blocks.STONE_BRICKS.defaultBlockState();
                    city.setGround(bx, y, bz, state);
                }
                city.setGround(bx, WALL_WALK_Y, bz,
                        Blocks.STONE_BRICK_SLAB.defaultBlockState());
            }
            if (sample % 22 == 0) {
                city.setGround(x, WALL_WALK_Y, z,
                        Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                city.setGround(x, WALL_FEET_Y, z,
                        Blocks.SPRUCE_FENCE.defaultBlockState());
                city.setGround(x, WALL_FEET_Y + 1, z,
                        ModBlocks.MARKET_BANNER.get().defaultBlockState());
            }
            if (Math.floorMod(sample, 58) == 0) {
                BlockState support = Math.floorMod(sample, 2) == 0
                        ? Blocks.DEEPSLATE_BRICKS.defaultBlockState()
                        : Blocks.STONE_BRICKS.defaultBlockState();
                for (int y = -1; y <= 8; y++) {
                    int bx = (int) Math.round(x - inwardX * 2);
                    int bz = (int) Math.round(z - inwardZ * 2);
                    city.setGround(bx, y, bz, y == 8
                            ? Blocks.STONE_BRICK_WALL.defaultBlockState()
                            : support);
                }
            }
            sample++;
        }
    }

    private static void buildNaturalEdge(Builder city, RandomSource random) {
        for (int cluster = 0; cluster < 150; cluster++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double radius = wallRadiusAt(angle)
                    + 9.0
                    + random.nextDouble() * 48.0;
            int x = (int) Math.round(Math.cos(angle) * radius);
            int z = (int) Math.round(Math.sin(angle) * radius);
            if (!city.insideOrganicBase(x, z, 4)
                    || !city.canReserve(x - 3, x + 3, z - 3, z + 3)) {
                continue;
            }
            city.reserve(x - 3, x + 3, z - 3, z + 3);
            switch (random.nextInt(6)) {
                case 0 -> buildSmallTree(city, x, z, true);
                case 1 -> {
                    for (int dx = -3; dx <= 3; dx++) {
                        for (int dz = -3; dz <= 3; dz++) {
                            if (random.nextFloat() < 0.33F) {
                                city.setGround(x + dx, 1, z + dz,
                                        random.nextBoolean()
                                                ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                                                : Blocks.MOSS_BLOCK.defaultBlockState());
                            }
                        }
                    }
                }
                case 2 -> {
                    city.fillGround(x - 3, x + 3, 0, 0, z - 3, z + 3,
                            Blocks.FARMLAND.defaultBlockState());
                    city.fillGround(x - 2, x + 2, 1, 1, z - 2, z + 2,
                            Blocks.WHEAT.defaultBlockState());
                    city.fillGround(x - 3, x + 3, 1, 1, z - 3, z - 3,
                            Blocks.OAK_FENCE.defaultBlockState());
                    city.fillGround(x - 3, x + 3, 1, 1, z + 3, z + 3,
                            Blocks.OAK_FENCE.defaultBlockState());
                }
                case 3 -> {
                    city.clearGround(x - 3, x + 3, -2, 1, z - 3, z + 3);
                    city.fillGround(x - 3, x + 3, -2, -1, z - 3, z + 3,
                            Blocks.WATER.defaultBlockState());
                    city.setGround(x, -2, z, Blocks.CLAY.defaultBlockState());
                }
                case 4 -> {
                    for (int dx = -2; dx <= 2; dx++) {
                        for (int dz = -2; dz <= 2; dz++) {
                            if (Math.abs(dx) + Math.abs(dz) <= 3) {
                                city.setGround(x + dx, 1, z + dz,
                                        Blocks.OAK_LEAVES.defaultBlockState());
                            }
                        }
                    }
                }
                default -> {
                    city.setGround(x, 1, z,
                            Blocks.AZALEA_LEAVES.defaultBlockState());
                    city.setGround(x + 1, 1, z,
                            Blocks.OAK_LEAVES.defaultBlockState());
                    city.setGround(x, 1, z + 1,
                            Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState());
                }
            }
        }
    }

    private static void buildStraightWall(
            Builder city,
            int edge,
            boolean horizontal
    ) {
        for (int coordinate = -WALL_EDGE; coordinate <= WALL_EDGE; coordinate++) {
            if (horizontal && Math.abs(coordinate) <= 14) {
                continue;
            }
            int sign = edge > 0 ? -1 : 1;
            for (int depth = 0; depth < 2; depth++) {
                int lateral = edge + sign * depth;
                int x = horizontal ? coordinate : lateral;
                int z = horizontal ? lateral : coordinate;
                city.fill(x, x, -1, 7, z, z,
                        Math.floorMod(coordinate + depth, 19) == 0
                                ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                                : depth == 1
                                ? Blocks.ANDESITE.defaultBlockState()
                                : Blocks.STONE_BRICKS.defaultBlockState());
                city.set(x, WALL_WALK_Y, z,
                        Blocks.STONE_BRICK_SLAB.defaultBlockState());
            }
            boolean buttress = Math.floorMod(coordinate, 29) == 0;
            if (buttress && Math.abs(coordinate) > 24) {
                int outward = edge + (edge > 0 ? 1 : -1);
                int bx = horizontal ? coordinate : outward;
                int bz = horizontal ? outward : coordinate;
                city.fill(bx, bx, -1, 7, bz, bz,
                        Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                city.set(bx, WALL_WALK_Y, bz,
                        Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
                city.set(bx, WALL_FEET_Y, bz,
                        Blocks.STONE_BRICK_WALL.defaultBlockState());
            }
            if (Math.floorMod(coordinate + edge, 6) == 0) {
                int outer = edge + (edge > 0 ? 1 : -1);
                int px = horizontal ? coordinate : outer;
                int pz = horizontal ? outer : coordinate;
                city.set(px, WALL_FEET_Y, pz,
                        Math.floorMod(coordinate, 12) == 0
                                ? Blocks.DEEPSLATE_TILE_WALL.defaultBlockState()
                                : Blocks.STONE_BRICK_WALL.defaultBlockState());
            }
            if (Math.floorMod(coordinate, 17) == 0) {
                int inner = edge + (edge > 0 ? -2 : 2);
                int lx = horizontal ? coordinate : inner;
                int lz = horizontal ? inner : coordinate;
                city.set(lx, WALL_FEET_Y, lz,
                        Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                city.set(lx, WALL_FEET_Y + 1, lz,
                        Blocks.SPRUCE_FENCE.defaultBlockState());
                city.set(lx, WALL_FEET_Y + 2, lz,
                        Blocks.LANTERN.defaultBlockState());
            }
        }
    }

    private static void buildCityWallTower(Builder city, int cx, int cz) {
        city.useGroundAt(cx - 5, cx + 5, cz - 5, cz + 5);
        city.clear(cx - 7, cx + 7, 1, 28, cz - 7, cz + 7);
        for (int y = -1; y <= 6; y++) {
            BlockState state = y <= 0
                    ? Blocks.COBBLED_DEEPSLATE.defaultBlockState()
                    : y >= 5
                    ? Blocks.STONE_BRICKS.defaultBlockState()
                    : Blocks.DEEPSLATE_BRICKS.defaultBlockState();
            for (int x = cx - 5; x <= cx + 5; x++) {
                for (int z = cz - 5; z <= cz + 5; z++) {
                    if (Math.abs(x - cx) == 5 || Math.abs(z - cz) == 5) {
                        city.set(x, y, z, state);
                    }
                }
            }
        }
        for (int y = 7; y <= 13; y++) {
            for (int x = cx - 5; x <= cx + 5; x++) {
                for (int z = cz - 5; z <= cz + 5; z++) {
                    if (Math.abs(x - cx) == 5 || Math.abs(z - cz) == 5) {
                        city.set(x, y, z,
                                Math.floorMod(y, 3) == 0
                                        ? Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState()
                                        : Blocks.STONE_BRICKS.defaultBlockState());
                    }
                }
            }
        }
        for (int y : new int[]{8, 11}) {
            city.clear(cx - 1, cx + 1, y, y + 1, cz - 5, cz - 5);
            city.clear(cx - 1, cx + 1, y, y + 1, cz + 5, cz + 5);
            city.clear(cx - 5, cx - 5, y, y + 1, cz - 1, cz + 1);
            city.clear(cx + 5, cx + 5, y, y + 1, cz - 1, cz + 1);
        }
        city.fill(cx - 6, cx + 6, 14, 14, cz - 6, cz + 6,
                Blocks.STONE_BRICK_SLAB.defaultBlockState());
        hipRoof(city, cx - 5, cx + 5, cz - 5, cz + 5, 15,
                Blocks.SPRUCE_PLANKS, Blocks.DEEPSLATE_TILES);
        city.fill(cx, cx, 19, 24, cz, cz,
                Blocks.DARK_OAK_FENCE.defaultBlockState());
        city.set(cx, 25, cz, Blocks.LANTERN.defaultBlockState());
        city.set(cx, 12, cz - 5, ModBlocks.MARKET_BANNER.get().defaultBlockState());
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

    private static void buildMainGatehouse(Builder city, int cz) {
        int cx = 0;
        int halfDepth = 8;
        city.useGroundAt(cx - 18, cx + 18, cz - halfDepth, cz + halfDepth);
        city.clear(cx - 19, cx + 19, 1, 32, cz - halfDepth, cz + halfDepth);
        for (int x = cx - 18; x <= cx + 18; x++) {
            for (int z = cz - halfDepth; z <= cz + halfDepth; z++) {
                city.set(x, -1, z, Blocks.COBBLED_DEEPSLATE.defaultBlockState());
                boolean passage = Math.abs(x - cx) <= 5;
                if (passage) {
                    city.set(x, 0, z, Blocks.POLISHED_ANDESITE.defaultBlockState());
                    if (Math.abs(z - cz) <= 1) {
                        city.set(x, 0, z, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
                    }
                    continue;
                }
                for (int y = 1; y <= 8; y++) {
                    city.set(x, y, z,
                            y <= 2
                                    ? Blocks.DEEPSLATE_BRICKS.defaultBlockState()
                                    : Blocks.STONE_BRICKS.defaultBlockState());
                }
            }
        }
        for (int y = 9; y <= 14; y++) {
            for (int x = cx - 18; x <= cx + 18; x++) {
                for (int z : new int[]{cz - halfDepth, cz + halfDepth}) {
                    city.set(x, y, z,
                            y == 14
                                    ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState()
                                    : Blocks.STONE_BRICKS.defaultBlockState());
                }
            }
            city.fill(cx - 6, cx + 6, y, y, cz - halfDepth, cz + halfDepth,
                    y == 9
                            ? Blocks.STONE_BRICK_SLAB.defaultBlockState()
                            : Blocks.STONE_BRICKS.defaultBlockState());
        }
        for (int x : new int[]{cx - 16, cx - 8, cx + 8, cx + 16}) {
            city.fill(x, x, 9, 17, cz - halfDepth - 1, cz - halfDepth - 1,
                    Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
            city.fill(x, x, 9, 17, cz + halfDepth + 1, cz + halfDepth + 1,
                    Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
        }
        city.fill(cx - 19, cx + 19, 15, 15, cz - halfDepth, cz + halfDepth,
                Blocks.DARK_OAK_PLANKS.defaultBlockState());
        for (int layer = 0; layer <= 7; layer++) {
            int y = 16 + layer;
            int z1 = cz - halfDepth + layer;
            int z2 = cz + halfDepth - layer;
            for (int x = cx - 20; x <= cx + 20; x++) {
                city.set(x, y, z1,
                        layer == 0
                                ? Blocks.DARK_OAK_STAIRS.defaultBlockState()
                                .setValue(StairBlock.FACING, Direction.SOUTH)
                                .setValue(StairBlock.HALF, Half.BOTTOM)
                                : Blocks.DEEPSLATE_TILES.defaultBlockState());
                city.set(x, y, z2,
                        layer == 0
                                ? Blocks.DARK_OAK_STAIRS.defaultBlockState()
                                .setValue(StairBlock.FACING, Direction.NORTH)
                                .setValue(StairBlock.HALF, Half.BOTTOM)
                                : Blocks.DEEPSLATE_TILES.defaultBlockState());
            }
            if (z1 == z2) {
                city.fill(cx - 20, cx + 20, y + 1, y + 1, z1, z1,
                        Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
            }
        }
        city.fill(cx - 20, cx + 20, 23, 23, cz, cz,
                Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
        addGateCrest(city, cx, cz, halfDepth);
    }

    private static void addGateCrest(
            Builder city,
            int cx,
            int cz,
            int halfDepth
    ) {
        Block background = Blocks.WOOL.blue();
        Block foreground = Blocks.WOOL.yellow();
        int halfWidth = CREST_910[0].length() / 2;
        for (int faceZ : new int[]{cz - halfDepth, cz + halfDepth}) {
            city.fill(cx - halfWidth - 3, cx + halfWidth + 3,
                    9, 20, faceZ, faceZ,
                    Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            city.fill(cx - halfWidth - 2, cx + halfWidth + 2,
                    10, 19, faceZ, faceZ,
                    background.defaultBlockState());
            boolean reverseColumns = faceZ == cz - halfDepth;
            placeCrest(
                    city,
                    cx - halfWidth,
                    faceZ,
                    12,
                    true,
                    background,
                    foreground,
                    reverseColumns
            );
            BlockState gateBanner = ModBlocks.MARKET_BANNER.get()
                    .defaultBlockState()
                    .setValue(
                            BannerBlock.ROTATION,
                            faceZ == cz - halfDepth ? 8 : 0
                    );
            city.set(cx - 16, 11, faceZ, gateBanner);
            city.set(cx + 16, 11, faceZ, gateBanner);
            city.set(cx, WALL_WALK_Y, faceZ,
                    Blocks.STONE_BRICK_SLAB.defaultBlockState());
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
        for (int z : new int[]{northGateZ() - 18, southGateZ() + 18}) {
            for (int x : new int[]{-24, 24}) {
                city.setGround(x, 1, z,
                        Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                city.setGround(x, 2, z,
                        Blocks.SPRUCE_FENCE.defaultBlockState());
                city.setGround(x, 3, z, Blocks.LANTERN.defaultBlockState());
            }
        }
    }

    private static void buildStructuredLandscaping(Builder city, RandomSource random) {
        for (int[] center : new int[][]{
                {-186, -58}, {186, -58}, {-186, 58}, {186, 58},
                {-72, -184}, {72, -184}, {-72, 184}, {72, 184}
        }) {
            int cx = center[0];
            int cz = center[1];
            if (!city.canReserve(cx - 6, cx + 6, cz - 6, cz + 6)) {
                continue;
            }
            city.reserve(cx - 6, cx + 6, cz - 6, cz + 6);
            city.clear(cx - 6, cx + 6, 1, 8, cz - 6, cz + 6);
            for (int x = cx - 5; x <= cx + 5; x++) {
                for (int z = cz - 5; z <= cz + 5; z++) {
                    city.set(x, 0, z, Blocks.GRASS_BLOCK.defaultBlockState());
                    boolean edge = Math.abs(x - cx) == 5 || Math.abs(z - cz) == 5;
                    if (edge && Math.floorMod(x * 5 + z * 7, 3) == 0) {
                        city.set(x, 1, z, flower(random).defaultBlockState());
                    }
                }
            }
            buildSmallTree(city, cx, cz, random.nextBoolean());
            for (int[] bench : new int[][]{
                    {cx - 3, cz + 3}, {cx + 3, cz + 3},
                    {cx - 3, cz - 3}, {cx + 3, cz - 3}
            }) {
                city.set(bench[0], 1, bench[1],
                        Blocks.DARK_OAK_STAIRS.defaultBlockState()
                                .setValue(StairBlock.FACING,
                                        bench[1] > cz ? Direction.NORTH : Direction.SOUTH));
                city.set(bench[0], 2, bench[1],
                        Blocks.DARK_OAK_FENCE.defaultBlockState());
            }
            city.set(cx - 4, 1, cz - 4, Blocks.LANTERN.defaultBlockState());
            city.set(cx + 4, 1, cz + 4, Blocks.LANTERN.defaultBlockState());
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
                {-40, -150}, {45, -175},
                {-170, -175}, {110, -70},
                {-50, 90}, {55, 105},
                {-130, 80}, {142, 8},
                {-80, 190}, {35, 165}
        };
    }

    private static ImportedLot imported(
            String path,
            int x,
            int z,
            Direction facing
    ) {
        return new ImportedLot(templateId("imported/" + path), x, z, facing, 0);
    }

    private static ImportedLot imported(
            String path,
            int x,
            int z,
            Direction facing,
            int yOffset
    ) {
        return new ImportedLot(
                templateId("imported/" + path),
                x,
                z,
                facing,
                yOffset
        );
    }

    private static double wallRadiusAt(double angle) {
        return 178.0
                + Math.sin(angle + 0.45) * 31.0
                + Math.sin(angle * 3.0 - 0.72) * 21.0
                + Math.sin(angle * 7.0 + 1.35) * 11.0
                + Math.sin(angle * 11.0 - 0.55) * 6.0;
    }

    private static double baseRadiusAt(double angle) {
        return Math.min(
                CITY_CLEAR_RADIUS,
                wallRadiusAt(angle) + 27.0
                        + Math.sin(angle * 5.0 + 1.1) * 7.0
        );
    }

    private static int terraceHeightAt(int x, int z) {
        double distance = Math.hypot(x, z);
        if (distance < 82.0) {
            return 0;
        }
        double blend = Math.min(1.0, (distance - 82.0) / 70.0);
        double value = (
                Math.sin(x * 0.018 + z * 0.009) * 1.25
                        + Math.cos(z * 0.015 - x * 0.006) * 1.15
                        + Math.sin((x + z) * 0.007) * 0.6
        ) * blend;
        return Math.max(-3, Math.min(3, (int) Math.round(value)));
    }

    static int northGateZ() {
        return (int) Math.round(-wallRadiusAt(-Math.PI / 2.0));
    }

    static int southGateZ() {
        return (int) Math.round(wallRadiusAt(Math.PI / 2.0));
    }

    private static boolean isGateOpening(int x, int z) {
        if (Math.abs(x) > GATE_HALF_WIDTH + 3) {
            return false;
        }
        return Math.abs(z - northGateZ()) <= 12
                || Math.abs(z - southGateZ()) <= 12;
    }

    static List<BlockPos> bannerPositions(BlockPos floor) {
        List<BlockPos> result = new ArrayList<>();
        for (int[] stall : STALL_CENTERS) {
            result.add(floor.offset(stall[0], 1, stall[1] + 3));
        }
        int wallSample = 0;
        for (double angle = 0.0; angle < Math.PI * 2.0; angle += 0.20) {
            int x = (int) Math.round(Math.cos(angle) * wallRadiusAt(angle));
            int z = (int) Math.round(Math.sin(angle) * wallRadiusAt(angle));
            if (wallSample % 22 == 0 && !isGateOpening(x, z)) {
                result.add(floor.offset(x, WALL_FEET_Y + 1, z));
            }
            wallSample++;
        }
        for (int index = 0; index < HOUSE_CENTERS.length; index++) {
            int[] house = HOUSE_CENTERS[index];
            Direction facing = HOUSE_FACINGS[index % HOUSE_FACINGS.length];
            result.add(bannerAtFacade(floor, house[0], house[1], facing, 5, 3));
        }
        for (BuildingLot lot : AUXILIARY_LOTS) {
            result.add(bannerAtFacade(
                    floor,
                    lot.x(),
                    lot.z(),
                    lot.facing(),
                    5,
                    3
            ));
        }
        for (int[] building : FUNCTION_CENTERS) {
            Direction facing = facingTowardCenter(building[0], building[1]);
            result.add(bannerAtFacade(floor, building[0], building[1], facing, 6, 4));
        }
        result.add(floor.offset(-16, 11, northGateZ() - 8));
        result.add(floor.offset(16, 11, northGateZ() - 8));
        result.add(floor.offset(-16, 11, northGateZ() + 8));
        result.add(floor.offset(16, 11, northGateZ() + 8));
        result.add(floor.offset(-16, 11, southGateZ() - 8));
        result.add(floor.offset(16, 11, southGateZ() - 8));
        result.add(floor.offset(-16, 11, southGateZ() + 8));
        result.add(floor.offset(16, 11, southGateZ() + 8));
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
            ensureBanner(level, position, null);
            MarketBanners.decorate(level, position);
        }
        decorateTemplateBanners(level, floor);
    }

    private static void decorateTemplateBanners(
            ServerLevel level,
            BlockPos floor
    ) {
        for (int index = 0; index < HOUSE_CENTERS.length; index++) {
            int[] center = HOUSE_CENTERS[index];
            int templateIndex = Math.floorMod(
                    index * 5 + index / 3,
                    HOUSE_TEMPLATE_IDS.size()
            );
            decorateTemplateBanner(
                    level,
                    floor,
                    HOUSE_TEMPLATE_IDS.get(templateIndex),
                    center[0],
                    center[1],
                    HOUSE_FACINGS[index % HOUSE_FACINGS.length]
            );
        }
        for (BuildingLot lot : AUXILIARY_LOTS) {
            decorateTemplateBanner(
                    level,
                    floor,
                    HOUSE_TEMPLATE_IDS.get(Math.floorMod(
                            lot.templateIndex(),
                            HOUSE_TEMPLATE_IDS.size()
                    )),
                    lot.x(),
                    lot.z(),
                    lot.facing()
            );
        }
        for (int index = 0; index < FUNCTION_CENTERS.length; index++) {
            int[] center = FUNCTION_CENTERS[index];
            decorateTemplateBanner(
                    level,
                    floor,
                    CIVIC_TEMPLATE_IDS.get(Math.floorMod(
                            index,
                            CIVIC_TEMPLATE_IDS.size()
                    )),
                    center[0],
                    center[1],
                    facingTowardCenter(center[0], center[1])
            );
        }
        decorateTemplateBanner(
                level,
                floor,
                CENTRAL_TRADING_HALL,
                0,
                0,
                Direction.SOUTH
        );
        for (ImportedLot lot : IMPORTED_LOTS) {
            if (lot.yOffset() > 0) {
                continue;
            }
            decorateTemplateBanner(
                    level,
                    floor,
                    lot.template(),
                    lot.x(),
                    lot.z(),
                    lot.facing()
            );
        }
    }

    private static void decorateTemplateBanner(
            ServerLevel level,
            BlockPos floor,
            Identifier templateId,
            int centerX,
            int centerZ,
            Direction facing
    ) {
        Vec3i size = level.getStructureTemplateManager()
                .get(templateId)
                .map(template -> template.getSize())
                .orElse(null);
        if (size == null || size.getX() <= 0 || size.getZ() <= 0) {
            return;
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
        int x;
        int z;
        if (facing == Direction.EAST) {
            x = x2 + 1;
            z = (z1 + z2) / 2;
        } else if (facing == Direction.WEST) {
            x = x1 - 1;
            z = (z1 + z2) / 2;
        } else if (facing == Direction.SOUTH) {
            x = (x1 + x2) / 2;
            z = z2 + 1;
        } else {
            x = (x1 + x2) / 2;
            z = z1 - 1;
        }
        BlockPos position = floor.offset(x, 4, z);
        ensureBanner(level, position, facing);
        MarketBanners.decorate(level, position);
    }

    private static void ensureBanner(
            ServerLevel level,
            BlockPos preferred,
            Direction facing
    ) {
        BlockPos target = preferred;
        for (int attempt = 0; attempt < 5; attempt++) {
            BlockState state = level.getBlockState(target);
            if (state.getBlock() == ModBlocks.MARKET_BANNER.get()) {
                return;
            }
            if (state.canBeReplaced()) {
                int rotation = facing == null
                        ? 0
                        : switch (facing) {
                            case SOUTH -> 0;
                            case WEST -> 4;
                            case NORTH -> 8;
                            case EAST -> 12;
                            default -> 0;
                        };
                level.setBlockAndUpdate(
                        target,
                        ModBlocks.MARKET_BANNER.get()
                                .defaultBlockState()
                                .setValue(BannerBlock.ROTATION, rotation)
                );
                return;
            }
            target = target.above();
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
                floor.offset(0, 1, 18),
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
                {-3, 2}, {3, 2}, {0, 4}, {0, 6}
        };
        int[] familyVariants = {0, 5, 7, 4};
        for (int family = 0; family < HOUSE_CENTERS.length; family++) {
            int[] house = HOUSE_CENTERS[family];
            Direction facing = HOUSE_FACINGS[family % HOUSE_FACINGS.length];
            BlockPos front = townFront(
                    floor,
                    house[0],
                    house[1],
                    facing,
                    15
            );
            String surname = FAMILY_SURNAMES.get(family % FAMILY_SURNAMES.size());
            String[] names = {
                    MALE_NAMES.get((family * 3) % MALE_NAMES.size())
                            + " · " + surname + " · 父亲",
                    FEMALE_NAMES.get((family * 3 + 1) % FEMALE_NAMES.size())
                            + " · " + surname + " · 母亲",
                    (family % 2 == 0
                            ? FEMALE_NAMES.get((family * 5 + 4) % FEMALE_NAMES.size())
                            : MALE_NAMES.get((family * 5 + 4) % MALE_NAMES.size()))
                            + " · " + surname + " · 孩子",
                    MALE_NAMES.get((family * 7 + 5) % MALE_NAMES.size())
                            + " · " + surname + " · 学徒"
            };
            for (int member = 0; member < memberOffsets.length; member++) {
                int[] offset = memberOffsets[member];
                int[] tangent = tangentOffset(facing, offset[0], offset[1]);
                tasks.add(new PopulationTask(
                        PopulationKind.FAMILY,
                        front.offset(tangent[0], 0, tangent[1]),
                        names[member],
                        familyVariants[member],
                        "",
                        "townmarket910_family_" + (family + 1)
                                + "_" + (member + 1)
                ));
            }
        }
        int[] specialVariants = {2, 5, 4, 3, 1, 9, 6, 10, 12, 8};
        String[] specialRoles = {
                "blacksmith", "innkeeper", "quartermaster", "priest",
                "captain", "steward", "baker", "gardener",
                "airship", "clerk"
        };
        BlockPos[] specialPositions = {
                floor.offset(145, 1, 80),
                floor.offset(-115, 1, 170),
                floor.offset(102, 1, 20),
                floor.offset(60, 1, 134),
                floor.offset(-146, 1, -100),
                floor.offset(0, 1, 26),
                floor.offset(-51, 1, -50),
                floor.offset(-20, 1, 180),
                floor.offset(215, 1, -129),
                floor.offset(10, 1, 5)
        };
        for (int index = 0; index < SPECIAL_NAMES.size(); index++) {
            tasks.add(new PopulationTask(
                    PopulationKind.SPECIAL,
                    specialPositions[index],
                    SPECIAL_NAMES.get(index),
                    specialVariants[index],
                    specialRoles[index],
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

    private static BlockPos townFront(
            BlockPos floor,
            int cx,
            int cz,
            Direction facing,
            int distance
    ) {
        return switch (facing) {
            case SOUTH -> floor.offset(cx, 1, cz + distance);
            case NORTH -> floor.offset(cx, 1, cz - distance);
            case EAST -> floor.offset(cx + distance, 1, cz);
            case WEST -> floor.offset(cx - distance, 1, cz);
            default -> floor.offset(cx, 1, cz + distance);
        };
    }

    private static int[] tangentOffset(Direction facing, int tangent, int outward) {
        int tx = 0;
        int tz = 0;
        if (facing.getAxis() == Direction.Axis.X) {
            tz = tangent;
            tx = facing == Direction.EAST ? outward : -outward;
        } else {
            tx = tangent;
            tz = facing == Direction.SOUTH ? outward : -outward;
        }
        return new int[]{tx, tz};
    }

    static boolean hasSpawnRoom(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty();
    }

    static BlockPos findSpawnNear(ServerLevel level, BlockPos target) {
        return findSpawnNear(level, target, 8);
    }

    static BlockPos findSpawnNear(ServerLevel level, BlockPos target, int maxRadius) {
        for (int radius = 0; radius <= maxRadius; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    for (int dy : new int[]{
                            0, 1, -1, 2, -2, 3, -3, 4, -4, 5, -5,
                            6, -6, 8, -8, 10, -10, 12, -12, 16, -16, 20, -20
                    }) {
                        BlockPos candidate = target.offset(dx, dy, dz);
                        if (hasSpawnRoom(level, candidate)
                                && level.getBlockState(candidate)
                                .getFluidState().isEmpty()) {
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
                new net.minecraft.world.phys.AABB(task.pos()).inflate(560.0, 96.0, 560.0);
        return switch (task.kind()) {
            case VENDOR -> exactlyOne(level.getEntitiesOfClass(
                    MarketVendor.class,
                    near,
                    vendor -> !vendor.isRemoved()
                            && vendor.entityTags().contains(task.tag())
            ));
            case STALL -> exactlyOne(level.getEntitiesOfClass(
                    Villager.class,
                    near,
                    villager -> !villager.isRemoved()
                            && villager.entityTags().contains(task.tag())
            ));
            case FAMILY -> exactlyOne(level.getEntitiesOfClass(
                    TownResident.class,
                    near,
                    resident -> !resident.isRemoved()
                            && resident.entityTags().contains(task.tag())
            ));
            case SPECIAL -> exactlyOne(level.getEntitiesOfClass(
                    TownResident.class,
                    near,
                    resident -> !resident.isRemoved()
                            && resident.entityTags().contains(task.tag())
            ));
            case GUARD -> exactlyOne(level.getEntitiesOfClass(
                    MarketGuard.class,
                    near,
                    guard -> !guard.isRemoved()
                            && guard.entityTags().contains(task.tag())
            ));
        };
    }

    private static <T extends Entity> boolean exactlyOne(List<T> entities) {
        if (entities.isEmpty()) {
            return false;
        }
        T keeper = entities.get(0);
        for (int index = 1; index < entities.size(); index++) {
            T duplicate = entities.get(index);
            TownMarketMod.LOGGER.warn(
                    "Discarding duplicate 910 town NPC {} with matching task tag",
                    duplicate.getUUID()
            );
            duplicate.discard();
        }
        return !keeper.isRemoved();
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
                resident.setNpcType(task.role());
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
        for (int degrees = 0; degrees < 360; degrees += 20) {
            if (Math.abs(degrees - 90) < 15 || Math.abs(degrees - 270) < 15) {
                continue;
            }
            double radians = Math.toRadians(degrees);
            int radius = (int) Math.round(wallRadiusAt(radians) - 1.0);
            positions.add(floor.offset(
                    (int) Math.round(Math.cos(radians) * radius),
                    WALL_FEET_Y,
                    (int) Math.round(Math.sin(radians) * radius)
            ));
        }
        positions.addAll(List.of(
                floor.offset(-10, 1, northGateZ() + 5),
                floor.offset(10, 1, northGateZ() + 5),
                floor.offset(-10, 1, southGateZ() - 5),
                floor.offset(10, 1, southGateZ() - 5),
                floor.offset(-24, 1, 72),
                floor.offset(24, 1, 72),
                floor.offset(-24, 1, 96),
                floor.offset(24, 1, 96)
        ));
        return positions;
    }

    private static List<String> guardRoles() {
        List<String> roles = new ArrayList<>();
        for (int guard = 0; guard < 14; guard++) {
            roles.add("城墙巡逻");
        }
        roles.addAll(List.of(
                "北门卫兵", "北门卫兵", "南门卫兵", "南门卫兵",
                "中央市场守卫", "中央市场守卫",
                "中央市场守卫", "中央市场守卫"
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

    private record BuildingLot(
            int x,
            int z,
            Direction facing,
            int templateIndex
    ) {
    }

    private record ImportedLot(
            Identifier template,
            int x,
            int z,
            Direction facing,
            int yOffset
    ) {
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
        private final boolean[][] reserved =
                new boolean[RESERVE_RADIUS * 2 + 1][RESERVE_RADIUS * 2 + 1];
        private final boolean[][] roadMask =
                new boolean[RESERVE_RADIUS * 2 + 1][RESERVE_RADIUS * 2 + 1];
        private final List<int[]> roadCells = new ArrayList<>();
        private final List<BoundingBox> buildings = new ArrayList<>();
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
            int surface = heightSampler.surfaceY(
                    floor.getX() + x,
                    floor.getZ() + z
            ) - floor.getY();
            return Math.max(-24, Math.min(24, surface));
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
            for (int x = Math.max(-RESERVE_RADIUS, Math.min(x1, x2));
                 x <= Math.min(RESERVE_RADIUS, Math.max(x1, x2));
                 x++) {
                for (int z = Math.max(-RESERVE_RADIUS, Math.min(z1, z2));
                     z <= Math.min(RESERVE_RADIUS, Math.max(z1, z2));
                     z++) {
                    if (reserved[x + RESERVE_RADIUS][z + RESERVE_RADIUS]
                            || roadMask[x + RESERVE_RADIUS][z + RESERVE_RADIUS]) {
                        return false;
                    }
                }
            }
            return true;
        }

        private void reserve(int x1, int x2, int z1, int z2) {
            for (int x = Math.max(-RESERVE_RADIUS, Math.min(x1, x2));
                 x <= Math.min(RESERVE_RADIUS, Math.max(x1, x2));
                 x++) {
                for (int z = Math.max(-RESERVE_RADIUS, Math.min(z1, z2));
                     z <= Math.min(RESERVE_RADIUS, Math.max(z1, z2));
                     z++) {
                    reserved[x + RESERVE_RADIUS][z + RESERVE_RADIUS] = true;
                }
            }
        }

        private boolean canPaintRoad(int x1, int x2, int z1, int z2) {
            for (int x = Math.max(-RESERVE_RADIUS, Math.min(x1, x2));
                 x <= Math.min(RESERVE_RADIUS, Math.max(x1, x2));
                 x++) {
                for (int z = Math.max(-RESERVE_RADIUS, Math.min(z1, z2));
                     z <= Math.min(RESERVE_RADIUS, Math.max(z1, z2));
                     z++) {
                    if (reserved[x + RESERVE_RADIUS][z + RESERVE_RADIUS]) {
                        return false;
                    }
                }
            }
            return true;
        }

        private void markRoad(int x1, int x2, int z1, int z2) {
            for (int x = Math.max(-RESERVE_RADIUS, Math.min(x1, x2));
                 x <= Math.min(RESERVE_RADIUS, Math.max(x1, x2));
                 x++) {
                for (int z = Math.max(-RESERVE_RADIUS, Math.min(z1, z2));
                     z <= Math.min(RESERVE_RADIUS, Math.max(z1, z2));
                     z++) {
                    if (!roadMask[x + RESERVE_RADIUS][z + RESERVE_RADIUS]) {
                        roadMask[x + RESERVE_RADIUS][z + RESERVE_RADIUS] = true;
                        roadCells.add(new int[]{x, z});
                    }
                }
            }
        }

        private List<int[]> roadCells() {
            return List.copyOf(roadCells);
        }

        private int[] roadTangent(int x, int z) {
            for (int radius = 1; radius <= 3; radius++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (dx == 0 && dz == 0
                                || Math.max(Math.abs(dx), Math.abs(dz)) != radius
                                || x + dx < -RESERVE_RADIUS
                                || x + dx > RESERVE_RADIUS
                                || z + dz < -RESERVE_RADIUS
                                || z + dz > RESERVE_RADIUS
                                || !roadMask[x + dx + RESERVE_RADIUS]
                                [z + dz + RESERVE_RADIUS]) {
                            continue;
                        }
                        int length = Math.max(Math.abs(dx), Math.abs(dz));
                        return new int[]{Integer.signum(dx) * length,
                                Integer.signum(dz) * length};
                    }
                }
            }
            return null;
        }

        private boolean isRoadJunction(int x, int z) {
            int neighbours = 0;
            for (int[] direction : new int[][]{
                    {1, 0}, {-1, 0}, {0, 1}, {0, -1}
            }) {
                int px = x + direction[0];
                int pz = z + direction[1];
                if (px >= -RESERVE_RADIUS && px <= RESERVE_RADIUS
                        && pz >= -RESERVE_RADIUS && pz <= RESERVE_RADIUS
                        && roadMask[px + RESERVE_RADIUS][pz + RESERVE_RADIUS]) {
                    neighbours++;
                }
            }
            return neighbours >= 3;
        }

        private boolean insideOrganicBase(int x, int z, int margin) {
            if (x <= -CITY_CLEAR_RADIUS + margin
                    || x >= CITY_CLEAR_RADIUS - margin
                    || z <= -CITY_CLEAR_RADIUS + margin
                    || z >= CITY_CLEAR_RADIUS - margin) {
                return false;
            }
            double angle = Math.atan2(z, x);
            return Math.hypot(x, z) <= baseRadiusAt(angle) - margin;
        }

        private List<BoundingBox> getExistingBuildings() {
            return List.copyOf(buildings);
        }

        private void registerBuilding(BoundingBox bounds) {
            buildings.add(bounds);
        }

        private boolean intersectsChunk(
                int x1,
                int x2,
                int z1,
                int z2
        ) {
            return bounds.maxX() >= x1
                    && bounds.minX() <= x2
                    && bounds.maxZ() >= z1
                    && bounds.minZ() <= z2;
        }

        private boolean nearChunk(int x, int z, int margin) {
            return x >= bounds.minX() - margin
                    && x <= bounds.maxX() + margin
                    && z >= bounds.minZ() - margin
                    && z <= bounds.maxZ() + margin;
        }

        private BoundingBox nearestBuilding(BoundingBox candidate, int maxGap) {
            BoundingBox nearest = null;
            double best = Double.MAX_VALUE;
            for (BoundingBox existing : buildings) {
                int dx = Math.max(
                        0,
                        Math.max(
                                existing.minX() - candidate.maxX() - 1,
                                candidate.minX() - existing.maxX() - 1
                        )
                );
                int dz = Math.max(
                        0,
                        Math.max(
                                existing.minZ() - candidate.maxZ() - 1,
                                candidate.minZ() - existing.maxZ() - 1
                        )
                );
                double distance = Math.hypot(dx, dz);
                if (distance <= maxGap && distance < best) {
                    best = distance;
                    nearest = existing;
                }
            }
            return nearest;
        }

        private boolean canDecorateGap(int x, int z) {
            if (x < -RESERVE_RADIUS || x > RESERVE_RADIUS
                    || z < -RESERVE_RADIUS || z > RESERVE_RADIUS) {
                return false;
            }
            int indexX = x + RESERVE_RADIUS;
            int indexZ = z + RESERVE_RADIUS;
            return !reserved[indexX][indexZ] && !roadMask[indexX][indexZ];
        }

        private void connectToRoad(int startX, int startZ, int maxDistance) {
            int side = RESERVE_RADIUS * 2 + 1;
            if (startX < -RESERVE_RADIUS || startX > RESERVE_RADIUS
                    || startZ < -RESERVE_RADIUS || startZ > RESERVE_RADIUS) {
                return;
            }
            int startIndex = (startX + RESERVE_RADIUS) * side
                    + startZ + RESERVE_RADIUS;
            if (roadMask[startX + RESERVE_RADIUS][startZ + RESERVE_RADIUS]) {
                paintConnector(startX, startZ);
                return;
            }
            if (reserved[startX + RESERVE_RADIUS][startZ + RESERVE_RADIUS]) {
                return;
            }

            int[] parent = new int[side * side];
            java.util.Arrays.fill(parent, -1);
            parent[startIndex] = startIndex;
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            queue.add(new int[]{startX, startZ, 0});
            int[][] directions = {
                    {1, 0}, {-1, 0}, {0, 1}, {0, -1},
                    {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
            };
            int targetX = Integer.MIN_VALUE;
            int targetZ = Integer.MIN_VALUE;
            while (!queue.isEmpty() && targetX == Integer.MIN_VALUE) {
                int[] current = queue.removeFirst();
                if (current[2] >= maxDistance) {
                    continue;
                }
                for (int[] direction : directions) {
                    int x = current[0] + direction[0];
                    int z = current[1] + direction[1];
                    if (x < -CITY_CLEAR_RADIUS || x > CITY_CLEAR_RADIUS
                            || z < -CITY_CLEAR_RADIUS || z > CITY_CLEAR_RADIUS) {
                        continue;
                    }
                    int mapX = x + RESERVE_RADIUS;
                    int mapZ = z + RESERVE_RADIUS;
                    int index = mapX * side + mapZ;
                    if (parent[index] != -1 || reserved[mapX][mapZ]) {
                        continue;
                    }
                    parent[index] = (current[0] + RESERVE_RADIUS) * side
                            + current[1] + RESERVE_RADIUS;
                    if (roadMask[mapX][mapZ]) {
                        targetX = x;
                        targetZ = z;
                        break;
                    }
                    queue.addLast(new int[]{x, z, current[2] + 1});
                }
            }
            if (targetX == Integer.MIN_VALUE) {
                return;
            }
            int cursor = (targetX + RESERVE_RADIUS) * side
                    + targetZ + RESERVE_RADIUS;
            while (cursor != startIndex) {
                int x = cursor / side - RESERVE_RADIUS;
                int z = cursor % side - RESERVE_RADIUS;
                paintConnector(x, z);
                cursor = parent[cursor];
                if (cursor < 0) {
                    return;
                }
            }
            paintConnector(startX, startZ);
        }

        private void paintConnector(int x, int z) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int px = x + dx;
                    int pz = z + dz;
                    if (px < -CITY_CLEAR_RADIUS || px > CITY_CLEAR_RADIUS
                            || pz < -CITY_CLEAR_RADIUS || pz > CITY_CLEAR_RADIUS
                            || reserved[px + RESERVE_RADIUS][pz + RESERVE_RADIUS]) {
                        continue;
                    }
                    int hash = pathHash(px, pz, 1901);
                    BlockState paving = hash < 24
                            ? Blocks.POLISHED_ANDESITE.defaultBlockState()
                            : hash < 38
                            ? Blocks.ANDESITE.defaultBlockState()
                            : Blocks.STONE_BRICKS.defaultBlockState();
                    clearGround(px, px, 1, 4, pz, pz);
                    setGround(px, 0, pz, paving);
                    roadMask[px + RESERVE_RADIUS][pz + RESERVE_RADIUS] = true;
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
