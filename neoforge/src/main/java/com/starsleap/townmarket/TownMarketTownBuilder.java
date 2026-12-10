package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.core.Vec3i;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.PriorityQueue;
import java.util.function.IntUnaryOperator;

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
    private static final int LANDSCAPE_WALL_WALK = 15;
    private static final int FIELD_REACH = 104;
    private static final int OUTER_CHECKPOINT = 138;
    static final int TOWN_RADIUS = 125;
    static final int TOWN_NORTH_GATE = -104;
    static final int TOWN_SOUTH_GATE = 109;
    private static final int DISTRICT_RADIUS = 250;
    private static final int WIDE_GATE_DISTANCE = 218;
    private static final int GATE_WALK_HEIGHT = 18;
    private static final int DISTRICT_NORTH_GATE = -158;
    private static final int DISTRICT_SOUTH_GATE = 163;

    static int townGateZ(boolean expanded, boolean north) {
        return north ? (expanded ? DISTRICT_NORTH_GATE : TOWN_NORTH_GATE)
                : (expanded ? DISTRICT_SOUTH_GATE : TOWN_SOUTH_GATE);
    }
    private static final int[][] TOWN_STALLS = {
            {-25, 40}, {-15, 40}, {15, 40}, {25, 40},
            {-25, 54}, {-14, 55}, {14, 55}, {25, 54},
            {-25, 67}, {-14, 69}, {14, 69}, {25, 67}
    };
    private static final Identifier WATCHTOWER_COTTAGE = templateId("imported/watchtower_cottage");
    static final Identifier LANTERN_ARM = templateId("details/lantern_arm");
    static final Identifier COTTAGE_FLOWER_BOX = templateId("details/cottage_flower_box");
    private static final Identifier CHINESE_STREET_LANTERN = templateId("imported/chinese_street_lantern");
    private static final Identifier MEDIEVAL_BRIDGE = templateId("imported/medieval_bridge");
    private static final int GATE_HALF_DEPTH = 10;
    private static int mainStreetHalfWidth(Builder city) { return city.terrain.repairLayout() ? 4 : 6; }
    private static int serviceStreetHalfWidth(Builder city) { return city.terrain.repairLayout() ? 2 : 4; }
    private static int residentialStreetHalfWidth(Builder city) { return city.terrain.repairLayout() ? 1 : 2; }
    private static final int CIVIC_FRONT_Z = 23;
    private static final int CIVIC_AVENUE_X = 76;
    private static final List<String> NEIGHBORHOOD_VARIANTS = List.of(
            "cherry_farmhouse", "strawberry_cottage", "jungle_pavilion");
    private static final int MARKET_EDGE_NORTH = 38;
    private static final int MARKET_EDGE_SOUTH = 77;
    private static final int CROSS_MARKET_Z = TownLandform.CROSS_MARKET_Z;
    private static final int CIVIC_COURT_REACH = TownLandform.CIVIC_COURT_REACH;
    private static final int CIVIC_COURT_EDGE = TownLandform.CIVIC_COURT_EDGE;
    private static final int CIVIC_WING_REACH = 28;
    private static final int[] CROSS_MARKET_PAVILIONS = {39, 46, 64, 71};
    private static final int[] MARKET_PAVILIONS = {42, 52, 62, 72};
    private static final int[] PAVILION_STALLS = {11, 18, 25};
    private static final int[] MARKET_PILLARS = {7, 14, 21, 28};
    private static final Identifier FLOWER_SHIP = templateId("imported/flower_ship");
    private static final int FLOWER_SHIP_CENTER = 47;
    private static final int FLOWER_SHIP_OFFSET = 25;
    private static final Identifier TOWN_GATE = templateId("imported/town_gate");
    private static final Identifier MATCHED_WATCHTOWER = templateId("imported/matched_watchtower");
    private static final Identifier OAK_WATCHTOWER = templateId("imported/oak_watchtower");
    private static final Identifier OAK_WALL_WATCHTOWER = templateId("imported/oak_wall_watchtower");
    private static final String WALL_PATROL = "城墙巡逻";
    private static final List<String> WINDMILLS = List.of(
            "farm_windmill", "farm_windmill_1", "farm_windmill_2", "farm_windmill_3");
    private static final List<String> FARM_TEMPLATES = List.of(
            "guild_hall", "farm_cottage_1", "farm_cottage_2", "fisher_cottage");
    private static final int FARM_GROUPS = 4;
    private static final int FIELDS_PER_GROUP = 3;
    private static final int[] FARM_LANES = {17, 37, 57, 74};
    private static final int[] FARM_FIELD_EDGES = {7, 37, 68, 98, 126};
    private static final int FARM_WORKERS_PER_GROUP = FARM_LANES.length + 1;
    private static final int CITY_HOUSEHOLDS = 31;
    private static final int TOWN_POPULATION_TARGET = 236;
    private static final int NEIGHBORHOOD_CELL = 18;
    private static final int NEIGHBORHOOD_COLUMNS = 17;
    private static final DistrictLot[] DISTRICT_LOTS = {
            new DistrictLot("trading_hall", 0, -19, Rotation.NONE, "vendor", 18, 3, 70),
            new DistrictLot("warehouse_forge", 66, -15, Rotation.CLOCKWISE_90, "blacksmith"),
            new DistrictLot("bandel_tavern", -66, -14, Rotation.CLOCKWISE_90, "innkeeper"),
            new DistrictLot("medieval_grand_warehouse", 73, 57, Rotation.NONE, "quartermaster"),
            new DistrictLot("medieval_bakery", -54, 79, Rotation.CLOCKWISE_180, "baker"),
            new DistrictLot("cherry_pond", 49, 82, Rotation.NONE, "gardener"),
            new DistrictLot("stone_brick_clocktower", 47, -65, Rotation.NONE, "clerk"),
            new DistrictLot("tea_house", -75, 41, Rotation.NONE, "steward"),
            new DistrictLot("grand_medieval_tavern", -112, -47, Rotation.NONE, null),
            new DistrictLot("grand_guild_warehouse", 112, 8, Rotation.NONE, null),
            new DistrictLot("medieval_residential", -42, -74, Rotation.NONE, "home:0"),
            new DistrictLot("sakura_cottage", -88, -96, Rotation.CLOCKWISE_180, "home:1"),
            new DistrictLot("hearth_cottage", 91, -65, Rotation.COUNTERCLOCKWISE_90, "home:2"),
            new DistrictLot("azure_cherry_manor", 101, 109, Rotation.NONE, "home:3"),
            new DistrictLot("azure_house", -104, 102, Rotation.NONE, "home:4"),
            new DistrictLot("watchtower_cottage", 44, -124, Rotation.NONE, "captain"),
            new DistrictLot("crying_creeper_temple", -63, -133, Rotation.NONE, "priest"),
            new DistrictLot("sculk_temple", 125, -157, Rotation.NONE, null),
            new DistrictLot("airship_station_tower", 87, 158, Rotation.NONE, null),
            new DistrictLot("airship_short_wing", 125, 160, Rotation.NONE, null),
            new DistrictLot("leviathan_lighthouse", -137, 159, Rotation.NONE, null),
            new DistrictLot("barrel_cabin", -34, -190, Rotation.COUNTERCLOCKWISE_90, "home:5"),
            new DistrictLot("medieval_field_cottage", 44, -198, Rotation.NONE, "home:6"),
            new DistrictLot("barrel_cabin", 33, 195, Rotation.CLOCKWISE_90, "home:7"),
            new DistrictLot("medieval_field_cottage", -43, 206, Rotation.CLOCKWISE_180, "home:8"),
            new DistrictLot("medieval_residential", 72, 208, Rotation.CLOCKWISE_180, "home:9"),
            new DistrictLot("medieval_residential", -84, -49, Rotation.CLOCKWISE_90, "home:10"),
            new DistrictLot("barrel_cabin", -108, -17, Rotation.COUNTERCLOCKWISE_90, "home:11"),
            new DistrictLot("medieval_residential", 93, -26, Rotation.CLOCKWISE_90, "home:12"),
            new DistrictLot("hearth_cottage", 110, 67, Rotation.NONE, "home:13"),
            new DistrictLot("medieval_field_cottage", -101, 76, Rotation.CLOCKWISE_180, "home:14"),
            new DistrictLot("barrel_cabin", 36, 99, Rotation.CLOCKWISE_90, "home:15"),
            new DistrictLot("barrel_cabin", -32, 107, Rotation.COUNTERCLOCKWISE_90, "home:16"),
            new DistrictLot("medieval_residential", 52, 122, Rotation.CLOCKWISE_90, "home:17"),
            new DistrictLot("medieval_residential", -70, 112, Rotation.COUNTERCLOCKWISE_90, "home:18"),
            new DistrictLot("barrel_cabin", 17, -131, Rotation.NONE, "home:19"),
            new DistrictLot("hearth_cottage", -40, -43, Rotation.CLOCKWISE_90, "home:20"),
            new DistrictLot("barrel_cabin", 43, -36, Rotation.COUNTERCLOCKWISE_90, "home:21"),
            new DistrictLot("sakura_cottage", 43, 24, Rotation.CLOCKWISE_90, "home:22"),
            new DistrictLot("tea_house", -43, 27, Rotation.COUNTERCLOCKWISE_90, null),
            new DistrictLot("medieval_bakery", 74, -104, Rotation.CLOCKWISE_180, null),
            new DistrictLot("barrel_cabin", 10, 122, Rotation.CLOCKWISE_180, "home:23"),
            new DistrictLot("azure_house", -123, -79, Rotation.CLOCKWISE_90, "home:24"),
            new DistrictLot("medieval_field_cottage", -79, -208, Rotation.CLOCKWISE_180, "home:25"),
            new DistrictLot("sakura_cottage", 93, -214, Rotation.COUNTERCLOCKWISE_90, "home:26"),
            new DistrictLot("hearth_cottage", -91, 202, Rotation.NONE, "home:27"),
            new DistrictLot("barrel_cabin", 116, 208, Rotation.CLOCKWISE_90, "home:28"),
            new DistrictLot("medieval_field_cottage", 194, -44, Rotation.CLOCKWISE_90, "home:29"),
            new DistrictLot("barrel_cabin", -200, 54, Rotation.COUNTERCLOCKWISE_90, "home:30")
    };
    private static final int[][] TOWN_STOCK = {{-22, 59}, {22, 59}};
    private static final int[][] TOWN_CIVIC = {
            {67, -7}, {-65, -1}, {70, 63}, {68, -61}, {-61, -79}, {-72, 62}
    };
    private static final int[][] TOWN_HOMES = {
            {-31, -76}, {31, -77}, {-55, -52}, {54, -37}, {-55, -30},
            {59, 19}, {-52, 32}, {51, 45}, {-43, 72}, {43, 73}
    };
    private static final int[][] TOWER_APPROACHES = {
            {-74, -78}, {74, -78}, {-104, -12}, {104, -12}, {-75, 77}, {75, 77}
    };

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
    private static final String[] LANDSCAPE_CREST = {
            ".....10101.....",
            ".....11111.....",
            "...............",
            "..111..1..111..",
            "..1.1.11..1.1..",
            "..111..1..1.1..",
            "....1..1..1.1..",
            "..111.111.111..",
            "..............."
    };
    private static final String[] BUILDING_NAMES = {
            "铁匠铺", "旅店", "粮仓", "礼拜堂", "卫兵营房", "城镇仓库"
    };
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
        return build(floor, random, setter, chunkBounds, heightSampler, templatePlacer, null);
    }

    static void plan(BlockPos floor, RandomSource random, Setter setter, BoundingBox bounds,
                     MarketTownHeightGrid terrain, TemplatePlacer templates) {
        build(floor, random, setter, bounds, terrain::surfaceY, templates, terrain);
    }

    private static BlockPos build(BlockPos floor, RandomSource random, Setter setter,
                                  BoundingBox bounds, HeightSampler heightSampler,
                                  TemplatePlacer templatePlacer, MarketTownHeightGrid terrain) {
        Builder city = new Builder(
                floor,
                setter,
                bounds,
                heightSampler,
                templatePlacer,
                terrain
        );
        if (terrain != null && terrain.sixRings()) city.layoutSeed = random.nextLong();
        buildBase(city);
        city.setter.finishLandscape();
        if (city.planned) {
            reserveFortifications(city);
        }
        if (city.expanded()) {
            if (city.terrain.connectedFrontages()) {
                buildGradedMainStreets(city);
                buildMarketSquare(city);
                city.captureMainRoads();
                // Preserve the lower crossing, but only use it as a target after it joins the main network.
                for (Frontage outlet : city.frontages) city.joinExistingOutlet(outlet);
                city.frontages.clear();
                if (city.terrain.civicLayout()) {
                    buildCivicSquare(city);
                    if (city.terrain.ruralSettlements()) buildMatchedGateDefenses(city);
                    else for (int gate : new int[]{city.gate(true), city.gate(false)}) {
                        if (!city.terrain.sixRings() && !city.terrain.terraceStreets()) buildGateTowerPair(city, gate);
                        buildBorderCheckpoint(city, gate, Integer.signum(gate));
                        boolean forecourt = city.terrain.terraceStreets() && buildGateInspectionPlatforms(city, gate);
                        if (!forecourt && city.terrain.civicCrossroads()) forecourt = buildGateForecourt(city, gate);
                        if (city.terrain.gateTown() && !forecourt) planGateRegistrar(city, gate);
                        if (city.terrain.terraceStreets()) buildGateTowerPair(city, gate);
                        if (city.terrain.livedInTown()) buildGateSidePosts(city, gate);
                    }
                }
            }
            buildHarbor(city);
            if (city.terrain.largeCity() && !placeLargeCherryPark(city)) buildCherryPark(city);
            if (city.terrain.contourStreets()) buildContourCollectors(city, random.fork());
            else if (city.terrain.adaptiveLayout()) buildDistrictCollectors(city);
            if (city.terrain.largeCity()) buildLargeCityServices(city, random.fork());
            if (city.terrain.sixRings()) {
                buildExchangeAnnex(city, random.fork());
                buildCivicFunctions(city, random.fork());
            } else buildDistrictCenter(city);
            if (city.terrain.chapterTwoLayout()) {
                buildChapterFallbackStations(city);
                buildChapterWorks(city);
            }
            if (city.terrain.largeCity() || city.landscaped() && !city.terrain.sixRings() && !city.terrain.livedInTown()) {
                placeSkyAirship(city);
            }
            if (city.terrain.largeCity()) buildShoreNeighborhoodStreets(city);
            if (city.terrain.streetNetwork()) buildStreetNetwork(city);
            else if (city.terrain.terraceStreets()) buildTerraceLinks(city);
            if (city.terrain.settledCity()) buildBankStreets(city);
            if (city.terrain.largeCity()) buildCompleteBlueprintDistricts(city, random.fork());
            if (city.terrain.sixRings()) buildSixRingDistricts(city, random.fork());
            else if (city.terrain.largeCity()) buildLargeCityNeighborhoods(city, random);
            else if (city.terrain.contourStreets()) buildContourNeighborhoods(city, random);
            else if (city.terrain.adaptiveLayout()) buildAdaptiveNeighborhoods(city, random);
            else if (city.terrain.wide()) buildOuterNeighborhoods(city, random);
        } else if (city.planned) {
            buildCompactCenter(city, random);
        } else {
            buildCentralMarket(city, random);
            buildCivicDistrict(city, random);
            buildResidentialDistrict(city, random);
            buildAuxiliaryTownhouses(city, random);
            buildImportedDistrict(city, random);
        }
        buildPrimaryRoadNetwork(city, random);
        if (city.planned) {
            if (!city.terrain.connectedFrontages()) {
                city.paintPlannedRoads();
                if (city.gradedStreets()) connectBuildingFrontages(city);
            }
            if (city.expanded() && city.terrain.wide() && !city.terrain.sixRings() && !city.terrain.largeCity()) {
                buildProductionBelt(city, random);
            }
            if (!city.terrain.sixRings()) buildTownAmenities(city);
        }
        placeRoadJunctionPlazas(city, random);
        if (!city.expanded()) {
            placeOrganicBuildings(city, random);
        }
        if (!city.gradedStreets()) connectBuildingFrontages(city);
        if (city.planned && city.terrain.repairLayout()) city.blendStreetShoulders();
        buildStreetFurniture(city, random);
        if (city.expanded() && city.terrain.farmApproaches() && !city.terrain.civicCrossroads()) {
            landscapeTownStreets(city, random);
        }
        buildFortifications(city);
        if (city.planned) {
            if (!city.terrain.sixRings()) buildTownGardens(city, random);
            if (city.terrain.civicCrossroads()) fillNeighborhoodGaps(city, random.fork());
            if (city.terrain.gateTown()) fillCivicGaps(city, RandomSource.create(city.floor.asLong() ^ 0x39108dd9L));
            if (city.expanded()) {
                if (city.terrain.farmApproaches()) {
                    buildFarmApproaches(city, random);
                } else {
                    buildDistrictOutskirts(city, random);
                }
            } else {
                buildOutskirts(city, random);
            }
        } else {
            buildNaturalEdge(city, random);
            buildCrestAndSkyline(city);
            buildStructuredLandscaping(city, random);
        }
        if (city.terrain.neighborhoodInfill()) {
            buildNeighborhoodCrossings(city);
            buildNeighborhoodLoops(city, false);
            if (city.terrain.finishedEarthworks()) buildNeighborhoodLoops(city, true);
            fillStreetBlocks(city);
        }
        if (city.landscaped()) {
            if (city.terrain.livedInTown()) lightCivicAvenues(city);
            if (city.terrain.civicCrossroads()) decorateRoadEdges(city);
            else if (city.terrain.finishedRoads()) fillStreetLightGaps(city);
            lightPavedWays(city);
            planNeighborhoodResidents(city);
            planGroundGuards(city);
            if (city.terrain.gateTown()) planCivicPatrols(city);
            if (city.terrain.terraceStreets()) planMarketWatch(city);
            if (city.terrain.workingNeighborhoods()) {
                planGatePatrols(city);
                planAlleyStalls(city);
            }
        }
        if (city.terrain.largeCity()) {
            var missing = TownBlueprintCatalog.IDS.stream().filter(id -> !city.templatePlacer.hasPlaced(id)).toList();
            if (!missing.isEmpty()) TownMarketMod.LOGGER.warn("910 city at {} could not fit these blueprints: {}", city.floor, missing);
        }
        return floor.offset(0, 1, -10);
    }

    private static void planCivicPatrols(Builder city) {
        // Keep the two central patrols on separate approaches to the market, away from the gate posts.
        var mainRoads = new HashSet<>(city.mainRoads);
        for (int side : new int[]{-1, 1}) {
            var route = new ArrayList<BlockPos>();
            for (int distance = 6; distance <= 36; distance += 5) {
                int z = side < 0 ? -71 + distance : MARKET_EDGE_SOUTH + distance;
                BlockPos best = null;
                int closest = Integer.MAX_VALUE;
                for (int x = -16; x <= 16; x++) {
                    if (!mainRoads.contains(new TownFrontageRoutes.Cell(x, z)) || !city.canPaintRoad(x, x, z, z)) continue;
                    int d = Math.abs(x - side * 2);
                    var post = city.pavedPost(x, z, 0);
                    if (post != null && d < closest) {
                        best = post;
                        closest = d;
                    }
                }
                if (best != null) route.add(best);
            }
            if (route.size() >= 5) {
                for (int i = route.size() - 2; i > 0; i--) route.add(route.get(i));
                city.setter.npcRoute("city_patrol:civic_" + side, List.copyOf(route));
            }
        }
    }

    private static void planAlleyStalls(Builder city) {
        int count = 0;
        var used = new ArrayList<BlockPos>();
        for (var lane : city.terraceLinks) {
            if (count >= 4) break;
            var steps = lane.steps();
            if (steps.size() < 8) continue;
            var midpoint = steps.get(steps.size() / 2).cell();
            int x = midpoint.x(), z = midpoint.z();
            if (Math.abs(x) < 75 || Math.abs(z) > city.gate(false) - 24) continue;
            // Prefer the lane's verge, not the middle of its walking lane.
            var previous = steps.get(steps.size() / 2 - 1).cell();
            int dx = Integer.signum(x - previous.x()), dz = Integer.signum(z - previous.z());
            for (int side : new int[]{1, -1}) {
                int px = x - dz * side, pz = z + dx * side;
                Integer y = city.pavedGrounds.get(ChunkPos.pack(px, pz));
                if (y == null) continue;
                BlockPos post = city.floor.offset(px, y + 1, pz);
                if (used.stream().anyMatch(other -> other.distSqr(post) < 32 * 32)) continue;
                city.setter.npcPost("alley_stall:" + count++, post);
                used.add(post);
                // Put the goods cloth on a dry verge, never on the three-block walking lane.
                for (int d : new int[]{2, 3}) {
                    int vx = x - dz * side * d, vz = z + dx * side * d;
                    if (!city.canDecorateGap(vx, vz) || city.waterDepth(vx, vz) != 0
                            || Math.abs(city.groundAt(vx, vz) - y) > 1) continue;
                    city.earthwork(vx, vz, y, 2, Blocks.SPRUCE_PLANKS.defaultBlockState());
                    city.setAtLevel(vx, y + 1, vz, Blocks.CARPET.pick(DyeColor.BROWN).defaultBlockState());
                    city.reserve(vx, vx, vz, vz);
                    break;
                }
                break;
            }
        }
    }

    private static void planGatePatrols(Builder city) {
        for (boolean north : new boolean[]{true, false}) {
            String side = north ? "north" : "south";
            int gate = landscapeGate(city.terrain, north), outward = north ? -1 : 1;
            for (int squad = 0; squad < 4; squad++) {
                var path = new ArrayList<BlockPos>();
                for (int d = 24 + squad * 23; d <= 57 + squad * 23; d += 3) {
                    int z = gate + outward * d;
                    int x = city.approachCenter(gate, z) + (squad % 2 == 0 ? -2 : 2);
                    var point = city.pavedPost(x, z, 3);
                    if (point != null) path.add(point);
                }
                addPatrolCircuit(city, "gate_" + side + ":" + squad, path);
            }
            for (int squad = 0; squad < 2; squad++) {
                var path = new ArrayList<BlockPos>();
                for (int z = gate - outward * (12 + squad * 13); north ? z <= CROSS_MARKET_Z - 28 : z >= CROSS_MARKET_Z + 28;
                     z -= outward * 7) {
                    var point = city.pavedPost(squad == 0 ? -2 : 2, z, 4);
                    if (point != null) path.add(point);
                }
                addPatrolCircuit(city, "avenue_" + side + ":" + squad, path);
            }
        }
    }

    private static void addPatrolCircuit(Builder city, String key, List<BlockPos> path) {
        if (path.size() < 3) return;
        for (int i = path.size() - 2; i > 0; i--) path.add(path.get(i));
        city.setter.npcRoute("service_patrol:" + key, List.copyOf(path));
    }

    private static void planMarketWatch(Builder city) {
        // Off the nine-wide spine, but inside the continuous market paving.
        for (int end : new int[]{-1, 1}) for (int side : new int[]{-1, 1}) {
            int x = 5 * side, z = CROSS_MARKET_Z + 23 * end;
            var post = city.pavedPost(x, z, 0);
            if (post != null) city.setter.npcPost("market_watch:" + end + ":" + side, post);
        }
    }

    private static void planGroundGuards(Builder city) {
        Set<BlockPos> used = new HashSet<>();
        for (Frontage entry : city.guardFrontages) {
            BlockPos best = null;
            int bestScore = Integer.MAX_VALUE;
            for (int dz = -7; dz <= 7; dz++) for (int dx = -7; dx <= 7; dx++) {
                int x = entry.x() + dx;
                int z = entry.z() + dz;
                if (!city.canPaintRoad(x, x, z, z)) continue;
                Integer y = city.pavedGrounds.get(ChunkPos.pack(x, z));
                if (y == null || Math.abs(y - entry.y()) > 2) continue;
                BlockPos post = city.floor.offset(x, y + 1, z);
                int score = 3 * Math.abs(y - entry.y()) + dx * dx + dz * dz;
                if (score < bestScore && !used.contains(post)) {
                    best = post;
                    bestScore = score;
                }
            }
            if (best != null) {
                used.add(best);
                city.setter.npcPost("civic_guard:" + entry.x() + "_" + entry.z(), best);
            }
        }
        for (int side : new int[]{-1, 1}) {
            if (city.terrain.finishedRoads()) {
                for (int z : new int[]{-120, 102, 148}) {
                    for (int flank : new int[]{-1, 1}) {
                        BlockPos post = city.pavedPost(side * (z == 148 ? 100 : 53) + flank * 4, z, 12);
                        if (post != null && used.add(post)) {
                            city.setter.npcPost("sector_guard:街区" + side + "_" + z + ":" + flank, post);
                        }
                    }
                }
            }
            int patrol = side > 0 ? 4 : 5;
            List<BlockPos> route = new ArrayList<>();
            for (int z : new int[]{-68, -54, -40, -26}) {
                BlockPos post = city.pavedPost(side * 30, z, 4);
                if (post != null) route.add(post);
            }
            if (!route.isEmpty()) {
                city.setter.npcPost("ground_guard:" + patrol, route.getFirst());
                city.setter.npcRoute("ground_guard:" + patrol, List.copyOf(route));
            }
            BlockPos market = city.pavedPost(side * 3, 55, 0);
            if (market != null) city.setter.npcPost("ground_guard:" + (side < 0 ? 6 : 7), market);
            int gate = city.gate(side < 0);
            List<BlockPos> outer = new ArrayList<>();
            for (int distance : new int[]{24, 32, 40}) {
                int z = gate + side * distance;
                BlockPos post = city.pavedPost(farmApproachX(city.terrain, gate, z), z, 2);
                if (post != null) outer.add(post);
            }
            if (!outer.isEmpty()) {
                int index = side < 0 ? 8 : 9;
                city.setter.npcPost("ground_guard:" + index, outer.getFirst());
                city.setter.npcRoute("ground_guard:" + index, List.copyOf(outer));
            }
        }
    }

    private static void planNeighborhoodResidents(Builder city) {
        // Pick one paved place per street cell. Cells keep the crowd spread across the districts.
        int first = -(NEIGHBORHOOD_COLUMNS / 2) * NEIGHBORHOOD_CELL;
        for (int row = 0; row < NEIGHBORHOOD_COLUMNS; row++) {
            for (int column = 0; column < NEIGHBORHOOD_COLUMNS; column++) {
                int x = first + column * NEIGHBORHOOD_CELL;
                int z = first + row * NEIGHBORHOOD_CELL;
                if (!city.insideDistrict(x, z, 12) || Math.abs(x) <= 32 && z >= 30 && z <= 85) continue;
                int bias = pathHash(city.floor.getX() + x, city.floor.getZ() + z, 941);
                int preferredX = x + bias % 7 - 3;
                int preferredZ = z + bias / 7 % 7 - 3;
                BlockPos best = null;
                int distance = Integer.MAX_VALUE;
                for (int dx = -6; dx <= 6; dx++) {
                    for (int dz = -6; dz <= 6; dz++) {
                        int px = x + dx;
                        int pz = z + dz;
                        Integer y = city.pavedGrounds.get(ChunkPos.pack(px, pz));
                        if (y == null || !city.insideDistrict(px, pz, 10)) continue;
                        int score = Math.abs(px - preferredX) + Math.abs(pz - preferredZ);
                        if (score < distance) {
                            distance = score;
                            best = city.floor.offset(px, y + 1, pz);
                        }
                    }
                }
                if (best != null) {
                    city.setter.npcPost("neighbor:" + (row * NEIGHBORHOOD_COLUMNS + column), best);
                }
            }
        }
    }

    static List<Identifier> templateIds(MarketTownHeightGrid terrain) {
        List<Identifier> ids = new ArrayList<>();
        if (terrain.largeCity()) ids.addAll(TownBlueprintCatalog.IDS);
        ids.add(CENTRAL_TRADING_HALL);
        ids.add(WATCHTOWER_COTTAGE);
        ids.add(TOWN_GATE);
        ids.add(CHINESE_STREET_LANTERN);
        ids.add(MATCHED_WATCHTOWER);
        ids.add(FLOWER_SHIP);
        WINDMILLS.forEach(name -> ids.add(templateId("imported/" + name)));
        FARM_TEMPLATES.forEach(name -> ids.add(templateId("imported/" + name)));
        ids.add(templateId("imported/tea_house"));
        ids.add(MARKET_FOUNTAIN);
        ids.add(MARKET_CANOPY);
        ids.addAll(HOUSE_TEMPLATE_IDS);
        ids.addAll(CIVIC_TEMPLATE_IDS);
        ids.addAll(STALL_TEMPLATE_IDS);
        for (ImportedLot lot : IMPORTED_LOTS) {
            ids.add(lot.template());
        }
        if (terrain.repairLayout()) {
            ids.add(OAK_WATCHTOWER);
            ids.add(OAK_WALL_WATCHTOWER);
            ids.add(MEDIEVAL_BRIDGE);
            for (String name : List.of("town_hall", "civic_exchange", "cattle_barn", "earth_tree_statue",
                    "harbor_lighthouse", "cherry_park_tree")) ids.add(templateId("imported/" + name));
            NEIGHBORHOOD_VARIANTS.forEach(name -> ids.add(templateId("imported/" + name)));
            for (DistrictLot lot : DISTRICT_LOTS) ids.add(templateId("imported/" + lot.name()));
        }
        return List.copyOf(ids);
    }

    private static void buildBase(Builder city) {
        city.elevation = 0;
        city.flatSite = false;
        if (city.landscaped()) buildLandscape(city);
    }

    private static void buildLandscape(Builder city) {
        int extent = city.terrain.extent();
        for (int z = -extent + 2; z <= extent - 2; z++) {
            for (int x = -extent + 2; x <= extent - 2; x++) {
                double weight = landscapeWeight(city.terrain, x, z);
                if (weight <= 0) continue;
                int ground = city.groundAt(x, z);
                int natural = city.nativeGroundAt(x, z);
                int rock = ground - 4;
                boolean inside = city.hasTownFoundation(x, z);
                int water = city.waterDepth(x, z);
                if (inside) city.townFoundation(x, z, rock - water);
                if (inside || water == 0) {
                    city.setter.clearAbove(city.floor.getX() + x, city.floor.getY() + ground + 1, city.floor.getZ() + z);
                }
                if (water > 0) continue;
                if (!inside && rock > natural) {
                    city.fillAtLevel(x, natural, z, x, rock, z, Blocks.STONE.defaultBlockState());
                }
                city.fillAtLevel(x, rock + 1, z, x, ground - 1, z, Blocks.DIRT.defaultBlockState());
                int shade = pathHash(x, z, 937);
                city.setAtLevel(x, ground, z, !city.terrain.finishedRoads() && shade < 5 ? Blocks.COARSE_DIRT.defaultBlockState()
                        : Blocks.GRASS_BLOCK.defaultBlockState());
            }
        }
    }

    private static double landscapeWeight(MarketTownHeightGrid terrain, int x, int z) {
        double wall = terrainWallDistance(terrain, x, z);
        double inside = terrain.contouredLayout() ? TownLandform.feather(wall + 7, TownLandform.WALL_FEATHER)
                : Math.clamp((28 - wall) / 31, 0, 1);
        int gate = landscapeGate(terrain, z < 0);
        int distance = Math.abs(z) - Math.abs(gate);
        int center = farmApproachX(terrain, gate, z);
        double edge = 136 + 9 * Math.sin(z * 0.039 + terrain.origin().getX() * 0.11);
        double farms = Math.clamp((edge - Math.abs(x - center)) / 25, 0, 1)
                * Math.clamp((fieldReach(terrain) + 16.0 - distance) / 22, 0, 1);
        int featherEnd = terrain.contourStreets() ? outerRoadDistance(terrain, gate) + 31 : terrain.extent() - Math.abs(gate) - 1;
        double outerRoad = Math.clamp((39.0 - Math.abs(x - center)) / 17, 0, 1)
                * Math.clamp((featherEnd - distance) / 13.0, 0, 1);
        return Math.max(inside, distance < 0 ? 0 : Math.max(farms, outerRoad));
    }

    static int landscapeY(MarketTownHeightGrid terrain, int x, int z, int marketFloor) {
        BlockPos origin = terrain.origin();
        int wx = origin.getX() + x;
        int wz = origin.getZ() + z;
        int natural = terrain.surfaceY(wx, wz);
        double weight = landscapeWeight(terrain, x, z);
        if (weight <= 0 || terrain.waterDepth(wx, wz) > 0) return natural;
        double smooth = (natural * 2 + terrain.surfaceY(wx - 16, wz) + terrain.surfaceY(wx + 16, wz)
                + terrain.surfaceY(wx, wz - 16) + terrain.surfaceY(wx, wz + 16)) / 6.0;
        double ridge = Math.sin((x + origin.getX() * 0.07) * 0.026) * 2.4
                + Math.cos((z + origin.getZ() * 0.05) * 0.031) * 2.8;
        double core = Math.clamp((16 - terrainWallDistance(terrain, x, z)) / 40, 0, 1);
        int hillX = ruinHillX(terrain);
        double spur = Math.clamp(1 - Math.hypot(x - hillX, z + 102) / 48, 0, 1);
        double desired = smooth + core * (2 + ridge + 12 * spur * spur);
        desired = desired * (1 - core * 0.46) + (origin.getY() + 7 + ridge + 13 * spur * spur) * core * 0.46;
        double marketBlend = Math.max(0, 1 - Math.abs(x) / 62.0)
                * Math.max(0, 1 - Math.abs(z - 42) / 64.0);
        desired += (marketFloor - desired) * marketBlend;
        int adjacentWater = Math.max(Math.max(terrain.waterDepth(wx + 8, wz), terrain.waterDepth(wx - 8, wz)),
                Math.max(terrain.waterDepth(wx, wz + 8), terrain.waterDepth(wx, wz - 8)));
        int change = adjacentWater > 0 ? 2 : core > 0.4 ? 13 : 7;
        if (!terrain.contouredLayout()) return natural + (int) Math.round(weight * Math.clamp(desired - natural, -change, change));
        double wall = terrainWallDistance(terrain, x, z);
        double shoulder = TownLandform.feather(Math.abs(wall), TownLandform.WALL_FEATHER);
        // Follow the local ridge rather than pulling the whole wall up to civic elevation.
        desired += (smooth - desired) * shoulder;
        int shape = (int) Math.round(weight * Math.clamp(desired - natural, -change, change));
        double civic = TownLandform.civicWeight(x, z, terrain.streetNetwork());
        if (civic > 0) {
            int bench = Math.clamp(marketFloor - natural, -TownLandform.MAX_CUT, TownLandform.MAX_FILL);
            shape = (int) Math.round((1 - civic) * shape + civic * bench);
        }
        return natural + shape;
    }

    private static int ruinHillX(MarketTownHeightGrid terrain) {
        return pathHash(terrain.origin().getX(), terrain.origin().getZ(), 910) < 50 ? -97 : 97;
    }

    static int findWaterGate(MarketTownHeightGrid heights, int shoreX, int shoreZ, int waterY, Direction sea) {
        BlockPos shore = new BlockPos(shoreX, 0, shoreZ);
        if (terrainWallDistance(heights, shoreX, shoreZ) >= -16) return 0;
        // Locate the crossing with the same irregular wall geometry used by
        // the builder. The inner quay must finish before the start of the arch.
        int reach = heights.openCity() ? 310 : heights.adaptiveLayout() ? 224 : 150;
        for (int d = 28; d <= reach; d++) {
            BlockPos center = harborPoint(shore, sea, d, 0);
            if (terrainWallDistance(heights, center.getX(), center.getZ()) < -2.0) continue;
            if (d < 38 || Math.abs(center.getX()) < 24) return 0;
            boolean wet = true;
            for (int length = Math.min(29, d - 13); length <= d + 14 && wet; length++) {
                for (int width : new int[]{-5, 0, 5}) {
                    BlockPos p = harborPoint(shore, sea, length, width).offset(heights.origin());
                    if (heights.surfaceY(p.getX(), p.getZ()) != waterY || heights.waterDepth(p.getX(), p.getZ()) < 2) {
                        wet = false;
                        break;
                    }
                }
            }
            return wet ? d : 0;
        }
        return 0;
    }

    private static void buildHarbor(Builder city) {
        var harbor = city.terrain.harbor();
        if (harbor == null) return;
        ShipBerth berth = city.terrain.adaptiveLayout() ? adaptiveShipBerth(city.terrain, harbor) : null;
        // A researched site is rechecked against the same geometry at placement time.
        if (city.terrain.adaptiveLayout() && (berth == null || city.templatePlacer.size(FLOWER_SHIP) == null)) return;
        Direction seaward = harbor.seaward();
        BlockPos shore = new BlockPos(harbor.x(), harbor.waterY() - city.floor.getY(), harbor.z());
        BlockPos first = harborPoint(shore, seaward, -14, -13);
        BlockPos last = harborPoint(shore, seaward, 35, 13);
        int minX = Math.min(first.getX(), last.getX());
        int maxX = Math.max(first.getX(), last.getX());
        int minZ = Math.min(first.getZ(), last.getZ());
        int maxZ = Math.max(first.getZ(), last.getZ());
        int deck = shore.getY() + 2;
        BlockPos approach = harborPoint(shore, seaward, -15, 0);
        int approachY = city.groundAt(approach.getX(), approach.getZ());
        TownFrontageRoutes.Route harborAccess = null;
        if (city.terrain.connectedFrontages()) {
            // Some shore candidates sit on the city-wall belt. Route from an inland apron,
            // extending the boardwalk opening through the wall only if this route is actually adopted.
            for (int length : new int[]{-15, -20, -27, -34, -42}) {
                BlockPos at = harborPoint(shore, seaward, length, 0);
                int y = city.groundAt(at.getX(), at.getZ());
                if (city.waterDepth(at.getX(), at.getZ()) != 0 || Math.abs(2 * (deck - y)) > -length
                        || !city.canPaintRoad(at.getX(), at.getX(), at.getZ(), at.getZ())) continue;
                var trial = city.planFrontage(new Frontage(at.getX(), at.getZ(), y), seaward.getOpposite(),
                        165, minX, maxX, minZ, maxZ);
                if (trial == null) continue;
                boolean clear = true;
                for (int d = length + 1; d <= 25 && clear; d++) {
                    for (int across = -harborHalfWidth(d); across <= harborHalfWidth(d); across++) {
                        BlockPos column = harborPoint(shore, seaward, d, across);
                        if (city.pavedGrounds.containsKey(ChunkPos.pack(column.getX(), column.getZ()))) {
                            clear = false;
                            break;
                        }
                    }
                }
                if (!clear) continue;
                harborAccess = trial;
                city.harborApproachStart = length;
                approach = at;
                approachY = y;
                break;
            }
            if (harborAccess == null) return;
            BlockPos inlandSide = harborPoint(shore, seaward, city.harborApproachStart + 1, -4);
            BlockPos farSide = harborPoint(shore, seaward, city.harborApproachStart + 1, 4);
            minX = Math.min(minX, Math.min(inlandSide.getX(), farSide.getX()));
            maxX = Math.max(maxX, Math.max(inlandSide.getX(), farSide.getX()));
            minZ = Math.min(minZ, Math.min(inlandSide.getZ(), farSide.getZ()));
            maxZ = Math.max(maxZ, Math.max(inlandSide.getZ(), farSide.getZ()));
            city.commitFrontage(harborAccess);
        }
        city.setter.builtHarbor(harbor);
        city.harborBounds = new BoundingBox(minX, Integer.MIN_VALUE, minZ, maxX, Integer.MAX_VALUE, maxZ);
        city.reserve(minX, maxX, minZ, maxZ);
        city.harborDeck = deck;
        city.harborApproachY = approachY;
        for (int length = city.harborApproachStart + 1; length <= 25; length++) {
            int level = harborDeckLevel(city, length);
            int y = harborDeckY(city, length);
            int halfWidth = harborHalfWidth(length);
            for (int width = -halfWidth; width <= halfWidth; width++) {
                BlockPos point = harborPoint(shore, seaward, length, width);
                int x = point.getX();
                int z = point.getZ();
                city.setter.clearAbove(city.floor.getX() + x, city.floor.getY() + y + 1, city.floor.getZ() + z);
                city.setAtLevel(x, y, z, (city.terrain.connectedFrontages() && (level & 1) != 0
                        ? Blocks.SPRUCE_SLAB : Blocks.SPRUCE_PLANKS).defaultBlockState());
                if (city.terrain.connectedFrontages()) {
                    int bed = city.groundAt(x, z) - city.waterDepth(x, z) - 1;
                    if (city.waterDepth(x, z) == 0 || Math.floorMod(length, 5) == 0) {
                        city.fillAtLevel(x, Math.min(y - 1, bed), z, x, y - 1, z,
                                Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
                    }
                    city.fillAtLevel(x, y + 1, z, x, Math.max(y + 3, city.groundAt(x, z)), z, Blocks.AIR.defaultBlockState());
                    if ((level & 1) != 0) city.slabRoads.add(ChunkPos.pack(x, z));
                }
                city.markPaved(x, z, y);
                if (Math.abs(width) == halfWidth && Math.floorMod(length + 14, 5) == 0) {
                    int bed = city.groundAt(x, z) - city.waterDepth(x, z) - 1;
                    city.fillAtLevel(x, Math.min(y - 1, bed), z, x, y + 1, z, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
                    city.setAtLevel(x, y + 2, z, length == 21 ? bannerFacing(seaward) : Blocks.LANTERN.defaultBlockState());
                }
            }
        }
        if (harborAccess == null) city.frontages.add(new Frontage(approach.getX(), approach.getZ(), approachY));
        BlockPos sign = harborPoint(shore, seaward, -11, 3).atY(deck + (int) Math.round((approachY - deck) * 11 / 15.0) + 1);
        if (city.landscaped()) {
            placeServiceMarker(city, sign.below(), seaward.getOpposite(),
                    new String[]{"910 捕鱼码头", "鲜鱼与渔具", "栈桥通往泊位"});
        } else {
            city.setter.sign(city.floor.offset(sign), new String[]{"910 捕鱼码头", "鲜鱼与渔具", "栈桥尽头为泊位"});
        }
        for (int width : new int[]{-7, 6}) {
            BlockPos barrel = harborPoint(shore, seaward, 23, width).atY(deck + 1);
            setRelative(city, barrel, Blocks.BARREL.defaultBlockState());
            setRelative(city, barrel.above(), Blocks.LANTERN.defaultBlockState());
        }
        if (city.terrain.finishedRoads()) {
            int shipSide = 0;
            Vec3i size = city.templatePlacer.size(FLOWER_SHIP);
            if (berth != null) {
                buildFlowerShip(city, shore, seaward, berth.side(), berth.distance());
                shipSide = berth.side();
            } else if (size != null) {
                for (int length : new int[]{47, 55, 63, 71, 79}) {
                    if (shipSide != 0) break;
                    for (int side : new int[]{-1, 1}) {
                        if (!shipBerthClear(city, shore, seaward, length, side, size)) continue;
                        buildFlowerShip(city, shore, seaward, side, length);
                        shipSide = side;
                        break;
                    }
                }
            }
            if (shipSide == 0 && !city.terrain.adaptiveLayout()) {
                for (int side : new int[]{-1, 1}) {
                    int mooring = harbor.innerBay() ? 24 : 29;
                    if (!safeHarborRectangle(city, shore, seaward, mooring - 4, mooring + 4, side * 11 - 2, side * 11 + 2, 2)) continue;
                    buildMooredBoat(city, shore, seaward, side * 11, mooring, Blocks.DARK_OAK_PLANKS.defaultBlockState());
                    shipSide = side;
                    break;
                }
            }
            if (city.terrain.civicLayout()) buildHarborSentinels(city, shore, seaward, shipSide == 0 ? -1 : shipSide);
            for (int side : new int[]{-1, 1}) {
                BlockPos at = harborPoint(shore, seaward, 22, side * 4).atY(deck + 1);
                city.setter.npcPost("sector_guard:港口:" + side, city.floor.offset(at));
            }
            if (city.terrain.livedInTown()) planHarborGateGuards(city, shore, seaward);
        } else if (city.landscaped()) {
            int boatSide = harborShipSide(city.terrain, harbor);
            if (boatSide != 0 && city.templatePlacer.size(FLOWER_SHIP) != null) buildFlowerShip(city, shore, seaward, boatSide, FLOWER_SHIP_CENTER);
            else buildMooredBoat(city, shore, seaward, -10, 29, Blocks.DARK_OAK_PLANKS.defaultBlockState());
            buildHarborWatchtower(city, shore, seaward, boatSide > 0 ? -1 : 1);
        } else {
            buildMooredBoat(city, shore, seaward, 9, 24, Blocks.OAK_PLANKS.defaultBlockState());
            buildMooredBoat(city, shore, seaward, -10, 29, Blocks.DARK_OAK_PLANKS.defaultBlockState());
        }
        if (city.terrain.farmApproaches()) {
            buildFisherCottage(city, shore, seaward);
            if (city.landscaped()) {
                BlockPos fishLanding = harborPoint(shore, seaward, 20, -4).atY(harborDeckY(city, 20) + 1);
                city.setter.npcPost("fisher", city.floor.offset(fishLanding));
            }
        }
    }

    private static void planHarborGateGuards(Builder city, BlockPos shore, Direction sea) {
        var harbor = city.terrain.harbor();
        int gate = harbor.innerBay() ? harbor.waterGate() : Integer.MIN_VALUE;
        if (!harbor.innerBay()) {
            for (int along = city.harborApproachStart + 2; along <= 25; along++) {
                BlockPos at = harborPoint(shore, sea, along, 0);
                if (Math.abs(city.wallDistance(at.getX(), at.getZ())) <= 3) {
                    gate = along;
                    break;
                }
            }
        }
        if (gate == Integer.MIN_VALUE) return;
        if (harbor.innerBay()) {
            for (int side : new int[]{-1, 1}) for (int direction : new int[]{-1, 1}) {
                for (int distance : new int[]{10, 15, 20, 24}) {
                    BlockPos at = harborPoint(shore, sea, gate + direction * distance, side * 9);
                    int x = at.getX(), z = at.getZ();
                    if (Math.abs(city.wallDistance(x, z)) < 7 || !city.canReserve(x - 2, x + 2, z - 2, z + 2)) continue;
                    int y = shore.getY() + 2;
                    for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                        BlockPos plank = new BlockPos(x + dx, y, z + dz);
                        // Fixed marine lookout on piles, with the entire marked fairway kept open.
                        city.setAtLevel(plank.getX(), y, plank.getZ(), Blocks.SPRUCE_PLANKS.defaultBlockState());
                        if (Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                            int bed = city.groundAt(x + dx, z + dz) - city.waterDepth(x + dx, z + dz);
                            city.fillAtLevel(x + dx, Math.min(bed, y - 1), z + dz, x + dx, y - 1, z + dz,
                                    Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
                        }
                    }
                    city.setAtLevel(x + 1, y + 1, z + 1, Blocks.STONE_BRICK_WALL.defaultBlockState());
                    city.setAtLevel(x + 1, y + 2, z + 1, Blocks.LANTERN.defaultBlockState());
                    city.reserve(x - 2, x + 2, z - 2, z + 2);
                    city.setter.npcPost("harbor_gate_guard:" + side + ":" + direction, city.floor.offset(x, y + 1, z));
                    break;
                }
            }
            return;
        }
        for (int side : new int[]{-1, 1}) {
            for (int direction : new int[]{-1, 1}) {
                for (int distance = 4; distance <= 24; distance++) {
                    int along = gate + direction * distance;
                    if (along <= city.harborApproachStart || along > 25) continue;
                    BlockPos at = harborPoint(shore, sea, along, side * (harborHalfWidth(along) - 1));
                    var y = city.pavedGrounds.get(ChunkPos.pack(at.getX(), at.getZ()));
                    if (y == null || Math.abs(city.wallDistance(at.getX(), at.getZ())) <= 3
                            || harbor.inGateLane(at.getX(), at.getZ())) continue;
                    city.setter.npcPost("harbor_gate_guard:" + side + ":" + direction,
                            city.floor.offset(at.atY(y + 1)));
                    break;
                }
            }
        }
    }

    private static void buildFisherCottage(Builder city, BlockPos shore, Direction seaward) {
        Identifier id = templateId("imported/fisher_cottage");
        Vec3i size = city.templatePlacer.size(id);
        if (size == null) return;
        Direction across = seaward.getClockWise();
        for (int side : new int[]{1, -1}) {
            Direction facingPier = side > 0 ? across.getOpposite() : across;
            boolean trueEntrance = city.terrain.finishedRoads();
            Rotation rotation = rotationBetween(trueEntrance ? Direction.SOUTH : Direction.NORTH, facingPier);
            BlockPos gangway = districtLocal(trueEntrance ? new BlockPos(8, 4, 35) : new BlockPos(8, 4, 3), size, rotation);
            boolean turned = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
            int width = turned ? size.getZ() : size.getX();
            int depth = turned ? size.getX() : size.getZ();
            for (int length : new int[]{12, 18, 8, 23}) {
                BlockPos landing = harborPoint(shore, seaward, length, side * 18).atY(harborDeckY(city, length));
                BlockPos anchor = landing.subtract(gangway);
                int x1 = anchor.getX();
                int z1 = anchor.getZ();
                int x2 = x1 + width - 1;
                int z2 = z1 + depth - 1;
                int extent = city.terrain.extent();
                BlockPos center = anchor.offset(width / 2, 0, depth / 2);
                if (x1 < -extent || x2 > extent || z1 < -extent || z2 > extent
                        || !city.canReserve(x1, x2, z1, z2)
                        || city.waterDepth(center.getX(), center.getZ()) < 2) continue;
                if (city.terrain.repairLayout() && city.terrain.harbor().innerBay()) {
                    boolean inside = true;
                    for (int x : new int[]{x1, x2}) for (int z : new int[]{z1, z2}) {
                        inside &= city.wallDistance(x, z) < -7 && !city.terrain.harbor().inGateLane(x, z);
                    }
                    if (!inside) continue;
                }
                city.reserve(x1, x2, z1, z2);
                for (BlockPos foot : city.templatePlacer.foundation(id)) {
                    BlockPos post = anchor.offset(districtLocal(foot, size, rotation));
                    int bottom = city.groundAt(post.getX(), post.getZ()) - city.waterDepth(post.getX(), post.getZ());
                    city.fillAtLevel(post.getX(), Math.min(bottom, post.getY()), post.getZ(),
                            post.getX(), post.getY(), post.getZ(), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                }
                city.templatePlacer.place(id, city.floor.offset(anchor), rotation, city.bounds,
                        RandomSource.create(city.floor.asLong() ^ anchor.asLong()));
                if (city.terrain.furnishedFrontages()) {
                    furnishTownInterior(city, "fisher_cottage", city.floor.offset(anchor), size, rotation);
                }
                if (trueEntrance) {
                    for (int localZ = 28; localZ <= 35; localZ++) {
                        for (int localX = 7; localX <= 9; localX++) {
                            BlockPos step = anchor.offset(districtLocal(new BlockPos(localX, 4, localZ), size, rotation));
                            city.setAtLevel(step.getX(), step.getY(), step.getZ(), Blocks.SPRUCE_PLANKS.defaultBlockState());
                            city.fillAtLevel(step.getX(), step.getY() + 1, step.getZ(), step.getX(), step.getY() + 2,
                                    step.getZ(), Blocks.AIR.defaultBlockState());
                        }
                    }
                }
                int pierEdge = length >= 19 ? 8 : 2;
                for (int offset = pierEdge + 1; offset < 18; offset++) {
                    for (int widthOffset = -1; widthOffset <= 1; widthOffset++) {
                        BlockPos deck = harborPoint(shore, seaward, length + widthOffset, side * offset)
                                .atY(landing.getY());
                        setRelative(city, deck, Blocks.SPRUCE_PLANKS.defaultBlockState());
                        if (trueEntrance && widthOffset == 0 && Math.floorMod(offset, 5) == 0) {
                            int bed = city.groundAt(deck.getX(), deck.getZ()) - city.waterDepth(deck.getX(), deck.getZ());
                            city.fillAtLevel(deck.getX(), Math.min(bed, deck.getY() - 1), deck.getZ(),
                                    deck.getX(), deck.getY() - 1, deck.getZ(), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                        }
                        city.markPaved(deck.getX(), deck.getZ(), deck.getY());
                    }
                }
                BlockPos sign = harborPoint(shore, seaward, length + 2, side * 5).atY(landing.getY() + 1);
                city.setAtLevel(sign.getX(), sign.getY() - 1, sign.getZ(), Blocks.SPRUCE_PLANKS.defaultBlockState());
                city.setter.sign(city.floor.offset(sign), new String[]{"910 鱼货小屋", "沿栈桥前往"});
                return;
            }
        }
    }

    private static int harborHalfWidth(int length) {
        return length >= 19 ? 8 : length < -7 ? 4 : 2;
    }

    private static int harborDeckLevel(Builder city, int length) {
        if (!city.terrain.connectedFrontages()) return 2 * (harborDeckY(city, length) + 1);
        return TownRoadGrades.halfStepAt(2 * (city.harborApproachY + 1), 2 * (city.harborDeck + 1),
                Math.clamp(length - city.harborApproachStart, 0, -city.harborApproachStart), -city.harborApproachStart);
    }

    private static int harborDeckY(Builder city, int length) {
        if (city.terrain.connectedFrontages()) return TownRoadGrades.pavementY(harborDeckLevel(city, length));
        return city.harborDeck + (int) Math.round((city.harborApproachY - city.harborDeck) * Math.max(0, -length / 15.0));
    }

    private static BlockPos harborPoint(BlockPos shore, Direction seaward, int length, int width) {
        return shore.relative(seaward, length).relative(seaward.getClockWise(), width);
    }

    record ShipBerth(int side, int distance) {}

    static ShipBerth adaptiveShipBerth(MarketTownHeightGrid terrain, MarketTownHeightGrid.Harbor harbor) {
        BlockPos shore = new BlockPos(harbor.x(), harbor.waterY(), harbor.z());
        for (int distance : new int[]{47, 55, 63, 71, 79, 87, 95}) {
            for (int side : new int[]{-1, 1}) {
                int beam = side * FLOWER_SHIP_OFFSET;
                // The imported flower ship is 52 x 31. Keep its entire hull off the wall and out of the gate lane.
                if (!harborSpace(terrain, harbor, shore, distance - 26, distance + 25, beam - 16, beam + 14, 2)) continue;
                if (!harborSpace(terrain, harbor, shore, distance - 21, distance + 21, beam - 8, beam + 8, 5)) continue;
                int gangway = distance - 5;
                if (harborSpace(terrain, harbor, shore, 26, gangway + 1, -1, 1, 0)
                        && harborSpace(terrain, harbor, shore, gangway - 1, gangway + 1,
                                Math.min(0, beam), Math.max(0, beam), 0)) return new ShipBerth(side, distance);
            }
        }
        return null;
    }

    private static boolean harborSpace(MarketTownHeightGrid terrain, MarketTownHeightGrid.Harbor harbor, BlockPos shore,
                                        int first, int last, int left, int right, int minDepth) {
        for (int length = first; length <= last; length++) for (int width = left; width <= right; width++) {
            var p = harborPoint(shore, harbor.seaward(), length, width);
            int x = p.getX(), z = p.getZ();
            if (Math.abs(x) >= terrain.extent() || Math.abs(z) >= terrain.extent()) return false;
            double wall = terrainWallDistance(terrain, x, z);
            if (harbor.innerBay() ? wall > -7 || harbor.inGateLane(x, z) : wall < 9) return false;
            if (minDepth > 0) {
                var world = terrain.origin().offset(x, 0, z);
                if (terrain.waterDepth(world.getX(), world.getZ()) < minDepth
                        || terrain.surfaceY(world.getX(), world.getZ()) != harbor.waterY()) return false;
            }
        }
        return true;
    }

    static int harborShipSide(MarketTownHeightGrid terrain, MarketTownHeightGrid.Harbor harbor) {
        BlockPos shore = terrain.origin().offset(harbor.x(), 0, harbor.z());
        Direction sea = harbor.seaward();
        for (int side : new int[]{-1, 1}) {
            boolean clear = true;
            for (int length = FLOWER_SHIP_CENTER - 21; length <= FLOWER_SHIP_CENTER + 21 && clear; length += 7) {
                for (int beam : new int[]{-8, 0, 8}) {
                    BlockPos point = harborPoint(shore, sea, length, side * FLOWER_SHIP_OFFSET + beam);
                    if (terrain.waterDepth(point.getX(), point.getZ()) < 5
                            || terrain.surfaceY(point.getX(), point.getZ()) != harbor.waterY()) {
                        clear = false;
                        break;
                    }
                }
            }
            if (clear) return side;
        }
        return 0;
    }

    private static boolean safeHarborRectangle(Builder city, BlockPos shore, Direction sea, int first, int last,
                                               int left, int right, int minimumDepth) {
        for (int length = first; length <= last; length++) for (int beam = left; beam <= right; beam++) {
            BlockPos pos = harborPoint(shore, sea, length, beam);
            int x = pos.getX(), z = pos.getZ();
            if (Math.abs(x) >= city.terrain.extent() || Math.abs(z) >= city.terrain.extent()
                    || (city.terrain.harbor().innerBay()
                        ? city.wallDistance(x, z) > -7 || city.terrain.harbor().inGateLane(x, z)
                        : city.wallDistance(x, z) < 9.0)
                    || minimumDepth > 0 && (city.waterDepth(x, z) < minimumDepth || city.groundAt(x, z) != shore.getY())) {
                return false;
            }
        }
        return true;
    }

    private static boolean shipBerthClear(Builder city, BlockPos shore, Direction sea, int length, int side, Vec3i size) {
        int beam = side * FLOWER_SHIP_OFFSET;
        // Rotation preserves this footprint: use the template's actual length and beam, not its inner hull sample.
        if (!safeHarborRectangle(city, shore, sea, length - 26, length + size.getX() - 27,
                beam - 16, beam + size.getZ() - 17, 0)) return false;
        if (!safeHarborRectangle(city, shore, sea, length - 21, length + 21, beam - 8, beam + 8, 5)) return false;
        int gangway = length - 5;
        return safeHarborRectangle(city, shore, sea, 26, gangway + 1, -1, 1, 0)
                && safeHarborRectangle(city, shore, sea, gangway - 1, gangway + 1,
                Math.min(0, beam), Math.max(0, beam), 0);
    }

    private static void buildFlowerShip(Builder city, BlockPos shore, Direction sea, int side, int shipCenter) {
        Vec3i size = city.templatePlacer.size(FLOWER_SHIP);
        Rotation rotation = rotationBetween(Direction.EAST, sea);
        BlockPos midpoint = harborPoint(shore, sea, shipCenter, side * FLOWER_SHIP_OFFSET).atY(shore.getY() - 5);
        BlockPos anchor = midpoint.subtract(districtLocal(new BlockPos(26, 0, 16), size, rotation));
        int width = sea.getAxis() == Direction.Axis.X ? size.getX() : size.getZ();
        int depth = sea.getAxis() == Direction.Axis.X ? size.getZ() : size.getX();
        city.reserve(anchor.getX(), anchor.getX() + width - 1, anchor.getZ(), anchor.getZ() + depth - 1);
        BlockPos origin = city.floor.offset(anchor);
        city.templatePlacer.place(FLOWER_SHIP, origin, rotation, city.bounds, RandomSource.create(origin.asLong()));

        int gangwayEnd = shipCenter - 5;
        int gangwayRise = midpoint.getY() + 11 - city.harborDeck;
        for (int length = 25; length <= gangwayEnd + 1; length++) {
            double rise = gangwayRise * Math.clamp((length - 25) / (city.terrain.finishedRoads() ? gangwayEnd - 25.0 : 15.0), 0, 1);
            int halves = city.harborDeck * 2 + 2 + (int) Math.round(2 * rise);
            int y = city.terrain.finishedRoads() ? Math.floorDiv(halves - 1, 2) : city.harborDeck + (int) Math.round(rise);
            for (int w = -1; w <= 1; w++) {
                BlockPos deck = harborPoint(shore, sea, length, w).atY(y);
                placeHarborBoardwalk(city, deck);
                if (city.terrain.finishedRoads() && (halves & 1) != 0) {
                    setRelative(city, deck, Blocks.SPRUCE_SLAB.defaultBlockState());
                }
            }
        }
        for (int w = 2; w <= FLOWER_SHIP_OFFSET - 3; w++) {
            for (int length = gangwayEnd - 1; length <= gangwayEnd + 1; length++) {
                BlockPos deck = harborPoint(shore, sea, length, side * w).atY(midpoint.getY() + 11);
                placeHarborBoardwalk(city, deck);
            }
        }
        BlockPos flag = harborPoint(shore, sea, gangwayEnd - 2, side * 9).atY(midpoint.getY() + 12);
        setRelative(city, flag.below(), Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
        setRelative(city, flag, bannerFacing(sea.getOpposite()));
    }

    private static void buildHarborSentinels(Builder city, BlockPos shore, Direction sea, int shipSide) {
        for (int side : new int[]{shipSide, -shipSide}) {
            boolean lighthouse = side == shipSide;
            Identifier id = lighthouse ? templateId("imported/harbor_lighthouse") : OAK_WATCHTOWER;
            Vec3i size = city.templatePlacer.size(id);
            if (size == null) continue;
            for (int along : new int[]{16, 13, 19, 22, 26, 30}) {
                int lateral = side * (lighthouse ? 18 : 20);
                int radius = size.getX() / 2;
                if (!safeHarborRectangle(city, shore, sea, along - radius, along + radius,
                        lateral - radius, lateral + radius, 0)) continue;
                BlockPos center = harborPoint(shore, sea, along, lateral).atY(city.harborDeck);
                int x = center.getX(), z = center.getZ();
                if (!city.canReserve(x - radius, x + radius, z - radius, z + radius)) continue;
                city.reserve(x - radius, x + radius, z - radius, z + radius);
                Direction front = side < 0 ? sea.getClockWise() : sea.getCounterClockWise();
                for (int dz = -radius; dz <= radius; dz++) {
                    for (int dx = -radius; dx <= radius; dx++) {
                        BlockPos deck = center.offset(dx, 0, dz);
                        placeHarborBoardwalk(city, deck);
                        if (Math.abs(dx) == radius - 1 && Math.abs(dz) == radius - 1) {
                            int bed = city.groundAt(deck.getX(), deck.getZ()) - city.waterDepth(deck.getX(), deck.getZ());
                            city.fillAtLevel(deck.getX(), bed, deck.getZ(), deck.getX(), deck.getY() - 1, deck.getZ(),
                                    Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
                        }
                    }
                }
                if (lighthouse) {
                    Rotation rotation = rotationBetween(Direction.EAST, front);
                    BlockPos origin = city.floor.offset(center.offset(-radius, -1, -radius));
                    city.templatePlacer.place(id, origin, rotation, city.bounds, RandomSource.create(origin.asLong()));
                    BlockPos door = center.offset(-radius, 0, -radius)
                            .offset(districtLocal(new BlockPos(4, 0, 3), size, rotation));
                    for (int step = 1; step <= 3; step++) {
                        BlockPos landing = door.relative(front, step);
                        placeHarborBoardwalk(city, landing);
                        setRelative(city, landing, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                    }
                } else {
                    placeOakTower(city, id, center, front);
                    city.setter.npcPost("harbor_archer", city.floor.offset(towerArcherPerch(center, front)));
                }
                for (int offset = Math.abs(lateral) - radius - 1; offset >= 3; offset--) {
                    if (offset <= harborHalfWidth(along)) break;
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos point = harborPoint(shore, sea, along + dz, side * offset).atY(city.harborDeck);
                        if (!city.pavedGrounds.containsKey(ChunkPos.pack(point.getX(), point.getZ()))) {
                            placeHarborBoardwalk(city, point);
                        }
                    }
                }
                break;
            }
        }
    }

    private static void buildHarborWatchtower(Builder city, BlockPos shore, Direction sea, int preferredSide) {
        for (int side : new int[]{preferredSide, -preferredSide}) {
            for (int length : new int[]{16, 24, 32}) {
                BlockPos center = harborPoint(shore, sea, length, side * 17).atY(city.harborDeck);
                int x = center.getX();
                int z = center.getZ();
                if (Math.max(Math.abs(x), Math.abs(z)) + 3 >= city.terrain.extent()
                        || city.wallDistance(x, z) <= 8 || !city.canReserve(x - 2, x + 2, z - 2, z + 2)) continue;
                city.reserve(x - 2, x + 2, z - 2, z + 2);
                int join = Math.min(23, length - 3);
                for (int width = 2; width <= 17; width++) {
                    for (int along = join - 1; along <= join; along++) {
                        if (width <= (along >= 19 ? 8 : 2)) continue;
                        placeHarborBoardwalk(city, harborPoint(shore, sea, along, side * width).atY(city.harborDeck));
                    }
                }
                for (int along = join; along < length - 2; along++) {
                    placeHarborBoardwalk(city, harborPoint(shore, sea, along, side * 17).atY(city.harborDeck));
                }
                BlockPos post = buildLowLookout(city, x, z, city.harborDeck, city.harborDeck + 4, sea, false);
                city.setter.npcPost("harbor_archer", city.floor.offset(post));
                return;
            }
        }
    }

    private static void placeHarborBoardwalk(Builder city, BlockPos deck) {
        int x = deck.getX();
        int z = deck.getZ();
        city.reserve(x, x, z, z);
        city.fillAtLevel(x, deck.getY() + 1, z, x, deck.getY() + 2, z, Blocks.AIR.defaultBlockState());
        setRelative(city, deck, Blocks.SPRUCE_PLANKS.defaultBlockState());
        city.markPaved(x, z, deck.getY());
        if (pathHash(x, z, 911) < 9) {
            int bed = city.groundAt(x, z) - city.waterDepth(x, z);
            if (bed < deck.getY()) {
                city.fillAtLevel(x, bed, z, x, deck.getY() - 1, z, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
            }
        }
    }

    private static void buildMooredBoat(Builder city, BlockPos shore, Direction seaward, int offset, int center, BlockState hull) {
        for (int length = -4; length <= 4; length++) {
            int beam = Math.abs(length) >= 3 ? 1 : 2;
            for (int width = -beam; width <= beam; width++) {
                BlockPos point = harborPoint(shore, seaward, center + length, offset + width);
                setRelative(city, point, hull);
                if (Math.abs(width) == beam || Math.abs(length) == 4) {
                    setRelative(city, point.above(), hull);
                }
            }
        }
        BlockPos centerDeck = harborPoint(shore, seaward, center, offset);
        setRelative(city, centerDeck.relative(seaward, -2).above(), Blocks.BARREL.defaultBlockState());
        for (int y = 1; y <= 4; y++) {
            setRelative(city, centerDeck.above(y), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
        }
        for (int side = -1; side <= 1; side++) {
            setRelative(city, harborPoint(shore, seaward, center + 1, offset + side).above(3), Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.WHITE).defaultBlockState());
        }
        setRelative(city, centerDeck.above(5), Blocks.LANTERN.defaultBlockState());
    }

    private static void placeSkyAirship(Builder city) {
        Identifier id = templateId("imported/airship_short_wing");
        Vec3i size = city.templatePlacer.size(id);
        if (size == null) return;
        int side = Integer.signum(ruinHillX(city.terrain));
        int x = -side * 85;
        int z = 64;
        int ground = city.terrain.largeCity()
                ? Math.max(0, city.maxGround(x - size.getZ() / 2, x + size.getZ() / 2,
                        z - size.getX() / 2, z + size.getX() / 2))
                : city.maxGround(x - 24, x + 24, z - 24, z + 24);
        Rotation rotation = side > 0 ? Rotation.CLOCKWISE_90 : Rotation.COUNTERCLOCKWISE_90;
        BlockPos anchor = city.floor.offset(x - size.getZ() / 2, ground + 45, z - size.getX() / 2);
        city.templatePlacer.place(id, anchor, rotation, city.bounds, RandomSource.create(anchor.asLong()));
    }

    private static void buildCivicSquare(Builder city) {
        if (city.terrain.civicCrossroads()) {
            buildCivicWings(city);
            return;
        }
        for (int side : city.terrain.sixRings() ? new int[]{-1, 0} : new int[]{-1, 0, 1}) {
            String name = side == 0 ? "town_hall" : "civic_exchange";
            String role = city.terrain.townHallLayout()
                    ? (side == 0 ? "vendor" : side < 0 ? "guildmaster" : null)
                    : (side == 0 ? "guildmaster" : side < 0 ? "vendor" : null);
            Identifier id = templateId("imported/" + name);
            Vec3i size = city.templatePlacer.size(id);
            if (size == null) continue;
            int x = side < 0 ? -44 : side > 0 ? city.terrain.repairLayout() && !city.terrain.adaptiveLayout() ? 44 : 45 : 0;
            int z = CIVIC_FRONT_Z - (size.getX() - 1) / 2;
            DistrictLot lot = new DistrictLot(name, x, z, Rotation.NONE, role);
            Rotation rotation = rotationBetween(roadDistrictFront(city, name), Direction.SOUTH);
            Mirror mirror = side < 0 && city.terrain.adaptiveLayout() ? Mirror.LEFT_RIGHT : Mirror.NONE;
            placeDistrictLotAt(city, lot, false, id, size, x, z, rotation, mirror);
        }
    }

    private static void buildCivicWings(Builder city) {
        for (String name : List.of("town_hall", "civic_exchange")) {
            boolean hall = name.equals("town_hall");
            Identifier id = templateId("imported/" + name);
            Vec3i size = city.templatePlacer.size(id);
            if (size == null) continue;
            int inner = hall ? 7 : 35;
            int northMin = CROSS_MARKET_Z - CIVIC_WING_REACH - size.getX() + 1;
            int northMax = CROSS_MARKET_Z - CIVIC_WING_REACH;
            for (int side : new int[]{1, -1}) for (int end : new int[]{-1, 1}) {
                int x = (side > 0 ? inner : -inner - size.getZ() + 1) + size.getZ() / 2;
                int z = (end < 0 ? northMin : 2 * CROSS_MARKET_Z - northMax) + size.getX() / 2;
                // Mirror in world X/Z, including stairs and door hinges, not merely the lot centers.
                Rotation rotation = rotationBetween(roadDistrictFront(city, name), Direction.NORTH);
                if (side < 0 && end > 0) rotation = rotation.getRotated(Rotation.CLOCKWISE_180);
                Mirror mirror = side < 0 && end < 0 ? Mirror.LEFT_RIGHT
                        : side > 0 && end > 0 ? Mirror.FRONT_BACK : Mirror.NONE;
                String role = side > 0 && end < 0 && hall ? "vendor"
                        : side > 0 && end < 0 && !hall ? "guildmaster" : null;
                // The two diagonal exchange wings provide the original total of two worker rosters.
                var lot = new DistrictLot(name, x, z, rotation, role);
                placeDistrictLotAt(city, lot, false, id, size, x, z, rotation, mirror);
            }
        }
    }

    private static void buildDistrictCenter(Builder city) {
        if (!city.terrain.connectedFrontages()) {
            if (city.gradedStreets()) buildGradedMainStreets(city);
            buildMarketSquare(city);
        }
        if (city.terrain.civicLayout()) {
            placeDistrictLot(city, new DistrictLot("cattle_barn", 126, 99, Rotation.NONE, null), false);
            placeDistrictLot(city, new DistrictLot("earth_tree_statue", 48, 51, Rotation.NONE, null), false);
            if (!city.terrain.largeCity()) buildCherryPark(city);
        }
        for (DistrictLot lot : DISTRICT_LOTS) {
            if (city.terrain.largeCity() && isLargeCityService(lot)) continue;
            if (city.terrain.civicLayout() && lot.name().equals("trading_hall")) continue;
            if (city.terrain.civicLayout() && lot.name().equals("leviathan_lighthouse")) continue;
            if (city.terrain.civicLayout() && lot.name().equals("stone_brick_clocktower")) {
                lot = new DistrictLot(lot.name(), 131, -105, lot.rotation(), city.terrain.repairLayout() ? null : lot.role());
            }
            if (city.terrain.repairLayout() && lot.name().equals("medieval_field_cottage")) {
                lot = new DistrictLot("hearth_cottage", lot.x(), lot.z(), lot.rotation(), lot.role());
            }
            if (city.landscaped() && !selectDistrictBlueprint(city, lot)) continue;
            if (city.landscaped() && lot.name().equals("crying_creeper_temple")) {
                int hill = ruinHillX(city.terrain);
                lot = new DistrictLot(lot.name(), hill, -102, hill < 0 ? Rotation.NONE : Rotation.CLOCKWISE_180, lot.role());
            }
            if (city.terrain.farmApproaches()) {
                if (lot.name().equals("trading_hall")) {
                    lot = new DistrictLot("guild_hall", lot.x(), lot.z(), lot.rotation(), lot.role(),
                            18, 3, 70);
                } else if (!city.insideDistrict(lot.x(), lot.z(), 7)) {
                    // Keep large landmarks inside the walls and skip the old suburban houses.
                    if (lot.role() != null) continue;
                    lot = new DistrictLot(lot.name(), lot.x() * 3 / 4, lot.z() * 3 / 5, lot.rotation(), null);
                }
            }
            if (city.landscaped() && !isExchangeHall(lot.name()) && !lot.name().equals("crying_creeper_temple")) {
                lot = variedDistrictLot(city, lot);
            }
            if (city.terrain.civicLayout() && lot.role() != null && lot.role().startsWith("home:")) {
                String variant = neighborhoodVariant(city, lot.x(), lot.z(), 607);
                if (variant != null) {
                    String role = variant.equals("jungle_pavilion") ? null : lot.role();
                    if (placeDistrictLot(city, new DistrictLot(variant, lot.x(), lot.z(), lot.rotation(), role), false)) continue;
                }
            }
            placeDistrictLot(city, lot, false);
        }
        if (!city.terrain.farmApproaches()) {
            placeDistrictLot(city, new DistrictLot("medieval_bridge", 0, 183, Rotation.NONE, null), false);
        }
    }

    private static String neighborhoodVariant(Builder city, int x, int z, int salt) {
        int variant = pathHash(city.floor.getX() + x, city.floor.getZ() + z, salt) % 6;
        return variant < NEIGHBORHOOD_VARIANTS.size() ? NEIGHBORHOOD_VARIANTS.get(variant) : null;
    }

    private static void buildCherryPark(Builder city) {
        Identifier id = templateId("imported/cherry_park_tree");
        Vec3i size = city.templatePlacer.size(id);
        if (size == null) return;
        for (int z : new int[]{-15, 17, -48, 48}) {
            int x1 = -89 - size.getX(), z1 = z - size.getZ() / 2;
            int x2 = x1 + size.getX() - 1, z2 = z1 + size.getZ() - 1;
            if (!city.insideWallFootprint(x1, x2, z1, z2) || !city.canReserve(x1, x2, z1, z2)) continue;
            int ground = city.sampleGround(x1 + 26, x1 + 52, z1 + 25, z1 + 55);
            if (!city.buildableLot(x1, x2, z1, z2, ground)) continue;
            Frontage entry = new Frontage(x2 + 2, z, ground);
            var route = city.planFrontage(entry, Direction.EAST, 120, x1, x2, z1, z2, residentialStreetHalfWidth(city));
            if (route == null) continue;
            city.reserve(x1, x2, z1, z2);
            city.prepareDistrictFooting(id, size, Rotation.NONE, x1, z1, ground);
            BlockPos anchor = city.floor.offset(x1, ground, z1);
            city.templatePlacer.place(id, anchor, Rotation.NONE, city.bounds, RandomSource.create(anchor.asLong()));
            city.commitFrontage(route, residentialStreetHalfWidth(city));
            for (int dz = -3; dz <= 3; dz++) {
                for (int dx = -6; dx <= 1; dx++) {
                    // Leave the tree canopy in place above the park entrance.
                    int x = x2 + dx;
                    int y = entry.y();
                    city.setAtLevel(x, y, z + dz, Blocks.STONE_BRICKS.defaultBlockState());
                    city.fillAtLevel(x, Math.min(city.groundAt(x, z + dz), y) - 1, z + dz, x, y - 1,
                            z + dz, Blocks.COBBLESTONE.defaultBlockState());
                    city.fillAtLevel(x, y + 1, z + dz, x, Math.max(y + 2, city.groundAt(x, z + dz)),
                            z + dz, Blocks.AIR.defaultBlockState());
                }
            }
            placeDistrictMarker(city, entry, Direction.EAST, "cherry_park_tree");
            return;
        }
    }

    private static void buildDistrictCollectors(Builder city) {
        int index = 0;
        int extent = Math.abs(city.gate(true));
        for (int side : new int[]{-1, 1}) {
            for (int row = -extent + 32; row <= extent - 30; row += 42) {
                int phase = pathHash(city.floor.getX() + side, city.floor.getZ() + row, 862);
                int baseRow = row + phase % 7 - 3;
                for (int distance : new int[]{Math.round(extent * .71f), Math.round(extent * .58f), 112, 86}) {
                    int corridorLength = distance;
                    IntUnaryOperator bend = x -> baseRow + (int) Math.round(8 * Math.sin(
                            Math.abs(x) * Math.PI / (corridorLength + 9) + phase * .035));
                    int outerX = distance * side;
                    int outerZ = bend.applyAsInt(outerX);
                    if (!city.insideWallFootprint(outerX - 8, outerX + 8, outerZ - 8, outerZ + 8)) continue;
                    var route = city.planCollector(outerX, outerZ, bend);
                    if (route == null) continue;
                    addCollector(city, route, index++);
                    break;
                }
            }
        }
    }

    private static void buildContourCollectors(Builder city, RandomSource random) {
        int extent = Math.abs(city.gate(true));
        var layout = new SplittableRandom(random.nextLong());
        for (int side : new int[]{-1, 1}) {
            var guides = city.terrain.streetNetwork() ? TownNeighborhoodStreets.networkCorridors(extent, layout.split())
                    : city.terrain.openCity() ? TownNeighborhoodStreets.openCityCorridors(extent, layout.split())
                    : TownNeighborhoodStreets.corridors(extent, layout.split(), city.terrain.sixRings() || city.terrain.largeCity());
            for (var guide : guides) {
                // Fit the rounded wall locally before retrying on rough ground.
                int wallReach = guide.reach();
                if (city.terrain.streetNetwork()) while (wallReach > 66) {
                    int x = side * wallReach, z = guide.center(wallReach);
                    if (city.insideWallFootprint(x - 8, x + 8, z - 8, z + 8)) break;
                    wallReach -= 8;
                }
                for (int retreat : new int[]{0, 19, 42, 64}) {
                    int reach = wallReach - retreat;
                    if (city.terrain.streetNetwork() && reach < 58) break;
                    int outerX = side * reach;
                    int outerZ = guide.center(reach);
                    if (!city.insideWallFootprint(outerX - 8, outerX + 8, outerZ - 8, outerZ + 8)) continue;
                    var route = city.planContourCollector(outerX, outerZ, guide);
                    if (route != null) {
                        addCollector(city, route, city.collectors.size());
                        break;
                    }
                }
            }
        }
    }

    private static void buildShoreNeighborhoodStreets(Builder city) {
        if (city.terrain.harbor() == null) return;
        var shore = city.terrain.harbor();
        int side = shore.x() < 0 ? -1 : 1;
        int radius = Math.abs(city.gate(shore.z() < 0));
        // Follow the dry shoulders on either side of the harbor inlet. A short branch
        // can join an existing collector rather than forcing a new road across water.
        for (int end : new int[]{-1, 1}) {
            for (int distance : new int[]{119, 151, 184, 216}) {
                int row = shore.z() + end * distance;
                if (Math.abs(row) >= radius - 27) continue;
                for (int reach : new int[]{Math.min(radius, 237), 187, 135, 92}) {
                    var guide = new TownNeighborhoodStreets.Corridor(row, reach, -end * 3, end * 6, end * 12);
                    var route = city.planContourCollector(side * reach, guide.center(reach), guide);
                    if (route != null) { addCollector(city, route, city.collectors.size()); break; }
                }
            }
        }
    }

    /** Add a second access to dry outer neighborhoods that the dry-only collectors cannot reach. */
    private static void buildBankStreets(Builder city) {
        int extent = Math.abs(city.gate(true));
        for (int side : new int[]{-1, 1}) for (int band = -2; band <= 2; band++) {
            int preferred = band * extent / 3 + (pathHash(side, band, city.floor.getX()) % 23 - 11);
            for (int delta : new int[]{0, -12, 12, -24, 24, -36, 36}) {
                int z = preferred + delta;
                int reach = extent - 19;
                while (reach > 95 && city.wallDistance(side * reach, z) > -18) reach -= 5;
                if (reach <= 95 || city.waterDepth(side * reach, z) > 0) continue;
                var route = city.planBankStreet(side, reach, z);
                if (route == null) continue;
                int id = city.collectors.size();
                city.commitSettlementStreet(route, 2, true);
                city.collectors.add(route);
                city.setter.npcRoute("bank_street:" + id, city.streetFootsteps(route));
                break;
            }
        }
    }

    /** Look for short water crossings from existing streets before laying out the dry bank blocks. */
    private static void buildNeighborhoodCrossings(Builder city) {
        int radius = city.gate(false);
        for (int side : new int[]{1, -1}) {
            int serial = 0;
            var bridgeheads = new ArrayList<TownFrontageRoutes.Cell>();
            for (int row = -radius + 61; row < radius - 41; row += 71) {
                int offset = pathHash(side, row, city.floor.getZ()) % 15 - 7;
                for (int delta = 0; delta <= 29; delta++) {
                    int z = row + offset + ((delta & 1) == 0 ? -delta / 2 : (delta + 1) / 2) * 3;
                    if (bridgeheads.stream().anyMatch(head -> Math.abs(head.z() - z) < 57)) continue;
                    var route = city.planNeighborhoodCrossing(side, z, radius - 23);
                    if (route == null) continue;
                    city.commitSettlementStreet(route, 2, true);
                    city.setter.npcRoute("neighborhood_bridge:" + side + ":" + serial++, city.streetFootsteps(route));
                    bridgeheads.add(route.steps().getLast().cell());
                    break;
                }
            }
            buildShoreSpine(city, side, bridgeheads);
        }
    }

    /** Grow along the bank from each bridgehead, stopping at another public street where possible. */
    private static void buildShoreSpine(Builder city, int side, List<TownFrontageRoutes.Cell> bridgeheads) {
        int serial = 0, radius = city.gate(false);
        for (var head : bridgeheads) for (int direction : new int[]{-1, 1}) {
            var mouth = head;
            for (int leg = 0; leg < 7; leg++) {
                int z = mouth.z() + direction * (30 + pathHash(mouth.x(), mouth.z(), 1417) % 17);
                if (z <= -radius + 35 || z >= radius - 35) break;
                TownFrontageRoutes.Route road = null;
                for (int advance : new int[]{0, 18, 41, -16, 61, -32, -49, 79}) {
                    int x = mouth.x() + side * advance;
                    var next = new TownFrontageRoutes.Cell(x, z);
                    road = city.planShoreLeg(next, mouth, 2, 88);
                    if (road != null) break;
                }
                if (road == null) break;
                city.commitFrontage(road, 2, true);
                city.setter.npcRoute("shore_spine:" + side + ":" + serial++, city.streetFootsteps(road));
                var next = road.steps().getFirst().cell();
                // Stagger the mouths and try different lengths; some rows meet ponds or an earlier plot.
                for (int flank : new int[]{side, -side}) {
                    TownFrontageRoutes.Route cross = null;
                    for (int offset : new int[]{8 * flank, -7 * flank, 0, 14 * flank}) {
                        for (int reach : new int[]{73, 54, 36, 23}) {
                            var end = new TownFrontageRoutes.Cell(next.x() + flank * reach, next.z() + offset);
                            cross = city.planShoreLeg(end, next, 1, reach + 40);
                            if (cross != null) break;
                        }
                        if (cross != null) break;
                    }
                    if (cross == null) continue;
                    city.commitFrontage(cross, 1, true);
                    city.setter.npcRoute("shore_street:" + side + ":" + serial++, city.streetFootsteps(cross));
                }
                mouth = next;
            }
        }
    }

    /** Close the gaps in the existing street graph without moving earlier lots or gate villages. */
    private static void buildNeighborhoodLoops(Builder city, boolean infill) {
        int radius = city.gate(false);
        // A staggered second pass only links gaps left between existing streets and lots.
        int[] reaches = infill ? new int[]{85, 126, 175, 226, 276, 322} : new int[]{65, 105, 151, 201, 248, 302};
        for (int side : new int[]{1, -1}) {
            int serial = 0;
            for (int row = -radius + (infill ? 86 : 65); row <= radius - 39; row += 43) {
                int lanes = 0;
                for (int reach : reaches) {
                    if (lanes >= (infill ? 2 : 3)) break;
                    int hash = pathHash(side * reach, row, city.floor.getX());
                    int x = side * (reach + hash % 13 - 6), z = row + hash / 13 % 19 - 9;
                    var mid = new TownFrontageRoutes.Cell(x, z);
                    if (!city.canPaveNetworkLane(mid) || city.isRoadNear(x, z, 9)) continue;
                    var route = city.planNeighborhoodLoop(mid, false);
                    if (route == null) route = city.planNeighborhoodLoop(mid, true);
                    if (route == null) continue;
                    city.commitTerraceLink(route);
                    city.terraceLinks.add(route);
                    city.setter.npcRoute((infill ? "neighborhood_infill_loop:" : "neighborhood_loop:")
                            + side + ":" + serial++, city.streetFootsteps(route));
                    lanes++;
                }
            }
        }
    }

    private record TerraceMouths(TownFrontageRoutes.Cell a, TownFrontageRoutes.Cell b, int score) {}

    private static void buildStreetNetwork(Builder city) {
        int extent = Math.abs(city.gate(true));
        int id = 0;
        for (int side : new int[]{-1, 1}) {
            var branches = city.collectors.stream()
                    .filter(route -> Integer.signum(route.steps().getFirst().cell().x()) == side)
                    .sorted(Comparator.comparingInt(route -> route.steps().getLast().cell().z())).toList();
            // Place outer links first. The offsets differ by block and side to avoid straight parallel streets.
            for (int band : new int[]{76, 54, 31}) for (int i = 1; i < branches.size(); i++) {
                var north = branches.get(i - 1).steps();
                var south = branches.get(i).steps();
                int row = north.getLast().cell().z();
                int sharedReach = Math.min(Math.abs(north.getFirst().cell().x()), Math.abs(south.getFirst().cell().x()));
                int target = Math.min(extent * band / 100, sharedReach * band / 83)
                        + pathHash(row, side * band, 1204) % 29 - 14;
                var candidates = new ArrayList<TerraceMouths>();
                for (int a = 4; a < north.size() - 8; a += 6) {
                    var from = north.get(a).cell();
                    if (Math.abs(side * from.x() - target) > 31 || !city.terraceArea(from)) continue;
                    for (int b = 4; b < south.size() - 8; b += 6) {
                        var to = south.get(b).cell();
                        int dx = Math.abs(to.x() - from.x()), dz = to.z() - from.z();
                        if (dz < 21 || dz > 83 || dx > 24 || !city.terraceArea(to)) continue;
                        int offset = Math.abs(side * to.x() - target);
                        if (offset > 33) continue;
                        int rise = Math.abs(north.get(a).level() - south.get(b).level());
                        int score = 3 * (Math.abs(side * from.x() - target) + offset) + 2 * dx + dz + rise;
                        candidates.add(new TerraceMouths(from, to, score));
                    }
                }
                candidates.sort(Comparator.comparingInt(TerraceMouths::score));
                var tried = new ArrayList<TerraceMouths>();
                for (var candidate : candidates) {
                    // Budget searches per gap, and move the mouths when the first approach fails.
                    if (tried.stream().anyMatch(prev -> Math.abs(prev.a().x() - candidate.a().x()) < 9
                            && Math.abs(prev.b().x() - candidate.b().x()) < 9)) continue;
                    if (tried.size() >= 3) break;
                    tried.add(candidate);
                    var link = city.planTerraceLink(candidate);
                    if (link == null) continue;
                    registerTerraceLink(city, link, id++);
                    break;
                }
            }
        }
    }

    private static void registerTerraceLink(Builder city, TownFrontageRoutes.Route link, int id) {
        city.commitTerraceLink(link);
        city.terraceLinks.add(link);
        var route = link.steps().stream().map(step -> city.pavedPost(step.cell().x(), step.cell().z(), 0)).toList();
        city.setter.npcRoute("terrace_lane:" + id, route);
    }

    private static void buildTerraceLinks(Builder city) {
        // Link neighboring branches, never replace a collector or cross the civic court.
        int id = 0;
        for (int side : new int[]{-1, 1}) {
            var branches = city.collectors.stream().filter(route -> Integer.signum(route.steps().getFirst().cell().x()) == side)
                    .sorted(Comparator.comparingInt(route -> route.steps().getFirst().cell().z())).toList();
            int sideLinks = 0;
            for (int i = 1; i < branches.size() && sideLinks < 5; i++) {
                var north = branches.get(i - 1).steps();
                var south = branches.get(i).steps();
                var candidates = new ArrayList<TerraceMouths>();
                for (int a = 4; a < north.size() - 10; a += 6) for (int b = 4; b < south.size() - 10; b += 6) {
                    var from = north.get(a).cell();
                    var to = south.get(b).cell();
                    int dz = to.z() - from.z(), dx = Math.abs(to.x() - from.x());
                    if (dz < 18 || dz > 57 || dx > 19 || !city.terraceArea(from) || !city.terraceArea(to)) continue;
                    int rise = Math.abs(north.get(a).level() - south.get(b).level());
                    int score = 2 * dx + dz - Math.min(14, rise) + pathHash(from.x(), to.z(), 936) / 6;
                    candidates.add(new TerraceMouths(from, to, score));
                }
                candidates.sort(Comparator.comparingInt(TerraceMouths::score));
                for (var candidate : candidates.stream().limit(12).toList()) {
                    var link = city.planTerraceLink(candidate);
                    if (link == null) continue;
                    registerTerraceLink(city, link, id++);
                    sideLinks++;
                    break;
                }
            }
        }
    }

    private static void addCollector(Builder city, TownFrontageRoutes.Route route, int index) {
        city.commitFrontage(route, serviceStreetHalfWidth(city), true);
        city.collectors.add(route);
        if (index % 2 != 0 && (!city.terrain.gateTown() || index >= 8)) return;
        List<BlockPos> patrol = new ArrayList<>();
        int low = Math.min(8, route.steps().size() - 1);
        int high = Math.min(low + 37, route.steps().size() - 4);
        for (int i = low; i <= high; i += 4) {
            var step = route.steps().get(i);
            patrol.add(city.floor.offset(step.cell().x(), TownRoadGrades.pavementY(step.level()) + 1, step.cell().z()));
        }
        int count = patrol.size();
        for (int i = count - 2; i > 0; i--) patrol.add(patrol.get(i));
        if (count >= 4) city.setter.npcRoute((index % 2 == 0 ? "district_patrol:" : "city_patrol:collector_")
                + (index + 1), List.copyOf(patrol));
    }

    private static final List<String> DISTRICT_HOUSES = List.of("cherry_farmhouse", "strawberry_cottage", "hearth_cottage",
            "barrel_cabin", "farm_cottage_1", "farm_cottage_2");

    private static boolean isLargeCityService(DistrictLot lot) {
        return isCoreRole(lot.role()) || switch (lot.name()) {
            case "grand_medieval_tavern", "grand_guild_warehouse", "airship_station_tower", "sculk_temple" -> true;
            default -> false;
        };
    }

    private static void buildLargeCityServices(Builder city, RandomSource random) {
        var sites = parcelFronts(city, random, true);
        for (DistrictLot lot : DISTRICT_LOTS) {
            if (!isLargeCityService(lot) || placeDistrictLot(city, variedDistrictLot(city, lot), false)) continue;
            var nearest = new ArrayList<>(sites);
            nearest.sort(Comparator.comparingInt(site -> Math.abs(site.row().x() - lot.x())
                    + Math.abs(site.row().z() - lot.z())));
            int attempts = 0;
            for (var site : nearest) {
                if (insideCivicCourt(site.row().x(), site.row().z())) continue;
                if (placeOrientedCollectorLot(city, site.row(), site.front(), 9, lot.name(), lot.role()) || ++attempts >= 100) break;
            }
        }
    }

    /** Reserve scarce sites before the ordinary (repeatable) housing pass. */
    private static void buildCompleteBlueprintDistricts(Builder city, RandomSource random) {
        var sites = new ArrayList<>(parcelFronts(city, random, true));
        for (var link : city.terraceLinks) {
            for (int i = 5; i < link.steps().size() - 4; i += 8) {
                var row = link.steps().get(i).cell();
                for (var face : Direction.Plane.HORIZONTAL) sites.add(new ParcelFront(row, face));
            }
        }
        // The radial streets also serve neighborhoods where a collector retreated from a bay.
        for (var row : city.mainRoads) {
            if (pathHash(row.x(), row.z(), 1811) >= 9 || insideCivicCourt(row.x(), row.z())) continue;
            for (var face : Direction.Plane.HORIZONTAL) sites.add(new ParcelFront(row, face));
        }
        var catalogue = TownBlueprintCatalog.IDS.stream().filter(id -> city.templatePlacer.size(id) != null)
                .sorted(Comparator.<Identifier>comparingInt(id -> {
                    var size = city.templatePlacer.size(id);
                    return -(size.getX() * size.getZ());
                }).thenComparing(Identifier::getPath)).toList();
        for (Identifier id : catalogue) {
            if (city.templatePlacer.hasPlaced(id)) continue;
            String name = TownBlueprintCatalog.name(id);
            // Fixed precinct pieces must never move to a residential street.
            if (name.equals("town_gate") || name.equals("town_hall") || name.equals("civic_exchange")
                    || name.equals("airship_short_wing")) continue;
            for (boolean outside : new boolean[]{false, true}) {
                if (city.templatePlacer.hasPlaced(id)) break;
                for (ParcelFront site : sites) {
                    if (insideCivicCourt(site.row().x(), site.row().z())
                            || (city.wallDistance(site.row().x(), site.row().z()) > 0) != outside) continue;
                    if (TownBlueprintCatalog.residence(id) && site.front().getAxis() != Direction.Axis.Z) continue;
                    if (tryCatalogueLot(city, id, site, outside)) break;
                }
            }
            if (city.terrain.settledCity() && !city.templatePlacer.hasPlaced(id) && TownBlueprintCatalog.residence(id)) {
                // A house still faces north/south on a north/south street, but its access can turn
                // around the side of the front garden. Try both sides of the existing frontage.
                for (var site : sites) {
                    if (site.front().getAxis() != Direction.Axis.X || insideCivicCourt(site.row().x(), site.row().z())
                            || city.wallDistance(site.row().x(), site.row().z()) >= -17) continue;
                    for (int shift : new int[]{14, 26, 38}) {
                        var row = new TownFrontageRoutes.Cell(site.row().x() - site.front().getStepX() * shift, site.row().z());
                        if (tryCatalogueLot(city, id, new ParcelFront(row, Direction.NORTH), false)
                                || tryCatalogueLot(city, id, new ParcelFront(row, Direction.SOUTH), false)) break;
                    }
                    if (city.templatePlacer.hasPlaced(id)) break;
                }
            }
        }
    }

    private static boolean tryCatalogueLot(Builder city, Identifier id, ParcelFront site, boolean outside) {
        String name = TownBlueprintCatalog.name(id);
        var size = city.templatePlacer.size(id);
        var front = site.front();
        var rotation = rotationBetween(roadDistrictFront(city, name), front);
        boolean turned = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        int width = turned ? size.getZ() : size.getX(), depth = turned ? size.getX() : size.getZ();
        int length = front.getAxis() == Direction.Axis.X ? width : depth;
        var outlet = TownBlueprintCatalog.outlet(name, city.terrain.openCity());
        var door = outlet == null ? new BlockPos(width / 2, 1, depth / 2)
                : districtLocal(outlet.foot(), size, rotation, Mirror.NONE);
        // Align the authored outlet, not the centre of the bounding box, to the local street.
        for (int margin : new int[]{7, 13, 21, 33}) {
            int distance = length / 2 + margin;
            int cx = site.row().x() - distance * front.getStepX();
            int cz = site.row().z() - distance * front.getStepZ();
            if (front.getAxis() == Direction.Axis.Z) cx += width / 2 - door.getX();
            else cz += depth / 2 - door.getZ();
            int x1 = cx - width / 2, x2 = x1 + width - 1;
            int z1 = cz - depth / 2, z2 = z1 + depth - 1;
            if (Math.max(Math.abs(cx) + width, Math.abs(cz) + depth) >= city.terrain.extent()
                    || insideCivicCourt(cx, cz) || !city.canReserve(x1 - 1, x2 + 1, z1 - 1, z2 + 1)) continue;
            if (outside && city.terrain.openCity() && !inRuralBelt(city.terrain, x1, x2, z1, z2)) continue;
            boolean clear = true;
            for (int x : new int[]{x1, cx, x2}) for (int z : new int[]{z1, cz, z2}) {
                if (city.waterDepth(x, z) != 0 || (outside ? city.wallDistance(x, z) < 12 : city.wallDistance(x, z) > -9)) clear = false;
            }
            if (!clear) continue;
            // Market halls here are neighborhood facilities, not a second civic headquarters.
            if (!outside && outlet != null && !isExchangeHall(name) && !id.equals(FLOWER_SHIP) && (!name.equals("azure_house") || city.terrain.openCity())
                    && placeDistrictLotAt(city, new DistrictLot(name, cx, cz, rotation, null), false, id, size, cx, cz, rotation)) return true;
            if (placeCatalogueTerrace(city, id, name, size, rotation, front, door, outlet != null, x1, x2, z1, z2)) return true;
        }
        return false;
    }

    /** Full-footprint reservation for landscape pieces, secondary market halls and extension blocks. */
    private static boolean placeCatalogueTerrace(Builder city, Identifier id, String name, Vec3i size, Rotation rotation,
            Direction face, BlockPos door, boolean authored, int x1, int x2, int z1, int z2) {
        boolean basin = id.equals(FLOWER_SHIP);
        if (basin && !city.canReserve(x1 - 1, x2 + 1, z1 - 1, z2 + 1)) return false;
        int top = city.sampleGround(x1, x2, z1, z2) - buriedTerrainLayers(name);
        if (basin) top -= 6;
        int dx = x1 + door.getX(), dz = z1 + door.getZ();
        int ex = face == Direction.EAST ? x2 + 2 : face == Direction.WEST ? x1 - 2 : dx;
        int ez = face == Direction.SOUTH ? z2 + 2 : face == Direction.NORTH ? z1 - 2 : dz;
        var entrance = authored ? city.templatePlacer.authoredEntrance(id, size, rotation, Mirror.NONE, door, face) : null;
        int level = entrance == null ? 2 * (city.groundAt(ex, ez) + 1) : 2 * top + entrance.level();
        boolean elevated = name.equals("azure_house") && !city.terrain.openCity();
        int doorstep = top + door.getY() - 1;
        if (basin) level = 2 * (top + 12);
        if (elevated) level = 2 * (city.groundAt(ex, ez) + 1);
        boolean bridge = id.equals(MEDIEVAL_BRIDGE);
        boolean northSouth = rotation == Rotation.NONE || rotation == Rotation.CLOCKWISE_180;
        if (bridge && (face.getAxis() == Direction.Axis.Z) != northSouth) return false;
        if (bridge) {
            top -= 5;
            level = 2 * (top + 6);
        }
        var access = city.planFrontageAtLevel(new TownFrontageRoutes.Cell(ex, ez), level, face, 53, x1, x2, z1, z2, 1);
        if (access == null) return false;
        if (!city.buildableLot(x1, x2, z1, z2, top)) return false;
        int oppositeX = face == Direction.EAST ? x1 - 2 : face == Direction.WEST ? x2 + 2 : ex;
        int oppositeZ = face == Direction.SOUTH ? z1 - 2 : face == Direction.NORTH ? z2 + 2 : ez;
        var rear = bridge ? city.planFrontageAtLevel(new TownFrontageRoutes.Cell(oppositeX, oppositeZ), level,
                face.getOpposite(), 65, x1, x2, z1, z2, 1) : null;
        if (bridge && rear == null) return false;
        city.reserve(x1, x2, z1, z2);
        if (basin) {
            buildInlandShipBasin(city, x1, x2, z1, z2, top);
            city.setter.builtHarbor(new MarketTownHeightGrid.Harbor(ex, ez, city.floor.getY() + top + 4, face.getOpposite()));
        }
        else if (bridge) {
            for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
                int fromEnd = northSouth ? Math.min(z - z1, z2 - z) : Math.min(x - x1, x2 - x);
                int ground = city.groundAt(x, z);
                // Keep the underpass open; only the abutments carry solid foundations.
                int target = fromEnd < 7 ? top - 1 : top + 2;
                city.setter.clearAbove(city.floor.getX() + x, city.floor.getY() + target + 1, city.floor.getZ() + z);
                if (ground > target) city.fillAtLevel(x, target + 1, z, x, ground, z, Blocks.AIR.defaultBlockState());
                if (fromEnd < 7 && ground < top) city.fillAtLevel(x, ground, z, x, top - 1, z, Blocks.COBBLESTONE.defaultBlockState());
            }
        } else city.prepareDistrictFooting(id, size, rotation, x1, z1, top);
        var anchor = city.floor.offset(x1, top, z1);
        city.templatePlacer.place(id, anchor, rotation, city.bounds, RandomSource.create(anchor.asLong()));
        city.registerBuilding(new BoundingBox(x1, top, z1, x2, top + size.getY() - 1, z2));
        city.commitFrontage(access);
        if (bridge) {
            city.commitFrontage(rear);
            Direction cross = face.getClockWise();
            for (var end : List.of(new BlockPos(ex, 0, ez), new BlockPos(oppositeX, 0, oppositeZ))) {
                Direction inward = end.getX() == ex && end.getZ() == ez ? face.getOpposite() : face;
                for (int step = 1; step <= 2; step++) for (int side = -1; side <= 1; side++) {
                    var cell = end.relative(inward, step).relative(cross, side);
                    city.paveHalfStep(cell.getX(), cell.getZ(), level, Blocks.STONE_BRICKS.defaultBlockState());
                }
            }
            return true;
        }
        var entry = new Frontage(ex, ez, TownRoadGrades.pavementY(level));
        if (elevated) {
            buildHighDoorwalk(city, entry, face, dx, dz, doorstep);
            return true;
        }
        if (basin) {
            paintShipGangway(city, entry, face, dx, dz);
            return true;
        }
        if (entrance != null) joinAuthoredEntrance(city, entry, face, dx, dz, level, entrance);
        else {
            // Public viewing apron, not a fake front door through the structure.
            Direction across = face.getClockWise();
            for (int side = -1; side <= 1; side++) {
                int x = ex - face.getStepX() + side * across.getStepX();
                int z = ez - face.getStepZ() + side * across.getStepZ();
                city.paveHalfStep(x, z, level, Blocks.POLISHED_ANDESITE.defaultBlockState());
                city.connectedPavement.add(ChunkPos.pack(x, z));
            }
        }
        return true;
    }

    private static void paintShipGangway(Builder city, Frontage entry, Direction out, int doorX, int doorZ) {
        Direction across = out.getClockWise();
        for (int step = 1; step < Math.abs(entry.x() - doorX) + Math.abs(entry.z() - doorZ); step++) {
            for (int side = -1; side <= 1; side++) {
                int x = doorX + step * out.getStepX() + side * across.getStepX();
                int z = doorZ + step * out.getStepZ() + side * across.getStepZ();
                city.setAtLevel(x, entry.y(), z, Blocks.SPRUCE_PLANKS.defaultBlockState());
                city.protectWalkway(x, z, entry.y(), 2);
                city.markPaved(x, z, entry.y());
                city.reserve(x, x, z, z);
            }
        }
    }

    private static void buildHighDoorwalk(Builder city, Frontage entry, Direction out, int x, int z, int deck) {
        Direction across = out.getClockWise();
        int distance = Math.abs(entry.x() - x) + Math.abs(entry.z() - z);
        // The authored home has no ground-floor door. A ladder tower
        // at the edge of the lot meet the original upper spruce door via a catwalk.
        for (int step = 1; step <= distance - 2; step++) {
            BlockPos cell = new BlockPos(x, deck, z).relative(out, step);
            setRelative(city, cell, Blocks.SPRUCE_PLANKS.defaultBlockState());
            city.protectWalkway(cell.getX(), cell.getZ(), deck, 2);
            if (step >= 3) for (Direction side : new Direction[]{across, across.getOpposite()}) {
                var edge = cell.relative(side);
                setRelative(city, edge, Blocks.SPRUCE_PLANKS.defaultBlockState());
                setRelative(city, edge.above(), Blocks.SPRUCE_FENCE.defaultBlockState());
                if (step == distance - 2) {
                    city.fillAtLevel(edge.getX(), Math.min(entry.y(), city.groundAt(edge.getX(), edge.getZ())), edge.getZ(),
                            edge.getX(), deck - 1, edge.getZ(), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                }
            }
        }
        var ladder = new BlockPos(entry.x(), 0, entry.z()).relative(out.getOpposite());
        var support = ladder.relative(across);
        city.fillAtLevel(support.getX(), Math.min(entry.y(), city.groundAt(support.getX(), support.getZ())), support.getZ(),
                support.getX(), deck, support.getZ(), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
        city.fillAtLevel(ladder.getX(), entry.y() + 1, ladder.getZ(), ladder.getX(), deck + 1, ladder.getZ(),
                Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, across.getOpposite()));
        city.reserve(ladder.getX(), ladder.getX(), ladder.getZ(), ladder.getZ());
        city.reserve(support.getX(), support.getX(), support.getZ(), support.getZ());
    }

    private static void buildInlandShipBasin(Builder city, int x1, int x2, int z1, int z2, int top) {
        int surface = top + 4;
        for (int x = x1 - 1; x <= x2 + 1; x++) for (int z = z1 - 1; z <= z2 + 1; z++) {
            boolean rim = x == x1 - 1 || x == x2 + 1 || z == z1 - 1 || z == z2 + 1;
            int ground = city.groundAt(x, z);
            city.reserve(x, x, z, z);
            city.setAtLevel(x, top - 1, z, Blocks.STONE_BRICKS.defaultBlockState());
            city.fillAtLevel(x, top, z, x, surface + (rim ? 1 : 0), z,
                    (rim ? Blocks.STONE_BRICKS : Blocks.WATER).defaultBlockState());
            city.fillAtLevel(x, surface + (rim ? 2 : 1), z, x, Math.max(surface + 2, ground), z, Blocks.AIR.defaultBlockState());
        }
    }

    private static boolean placeLargeCherryPark(Builder city) {
        var id = templateId("imported/cherry_park_tree");
        var size = city.templatePlacer.size(id);
        if (size == null) return false;
        // This template is a tree and landscape, not a building with a door.
        // Reserve the whole park before the local streets subdivide the land.
        int radius = Math.abs(city.gate(true));
        var candidates = new ArrayList<ParcelFront>();
        for (int z = -radius + 60; z <= radius - 60; z += 11) {
            for (int x : new int[]{-24, -32, 94, 104, -54, 126, -76, 148}) {
                candidates.add(new ParcelFront(new TownFrontageRoutes.Cell(x, z), Direction.EAST));
            }
        }
        for (var site : candidates) {
            int x1 = site.row().x() - size.getX() - 3, z1 = site.row().z() - size.getZ() / 2;
            int x2 = x1 + size.getX() - 1, z2 = z1 + size.getZ() - 1;
            int z = site.row().z();
            if (!city.insideWallFootprint(x1, x2, z1, z2)) continue;
            int ground = city.sampleGround(x1 + 26, x1 + 52, z1 + 25, z1 + 55);
            if (!city.buildableLot(x1, x2, z1, z2, ground)) continue;
            if (!city.canReserve(x1, x2, z1, z2)) continue;
            var entry = new Frontage(x2 + 2, z, ground);
            var route = city.planFrontage(entry, Direction.EAST, 44, x1, x2, z1, z2);
            if (route == null) continue;
            city.reserve(x1, x2, z1, z2);
            city.prepareDistrictFooting(id, size, Rotation.NONE, x1, z1, ground);
            var anchor = city.floor.offset(x1, ground, z1);
            city.templatePlacer.place(id, anchor, Rotation.NONE, city.bounds, RandomSource.create(anchor.asLong()));
            city.commitFrontage(route);
            placeDistrictMarker(city, entry, Direction.EAST, "cherry_park_tree");
            return true;
        }
        return false;
    }

    private static void buildLargeCityNeighborhoods(Builder city, RandomSource random) {
        var sites = new ArrayList<>(parcelFronts(city, random.fork(), false));
        var linkSites = city.terrain.streetNetwork() ? new ArrayList<ParcelFront>() : sites;
        for (var link : city.terraceLinks) {
            var steps = link.steps();
            for (int i = 8 + random.nextInt(5); i < steps.size() - 8; i += 12 + random.nextInt(7)) {
                var row = steps.get(i).cell();
                // Keep house axes north/south; curved lanes may be approached from either door side.
                linkSites.add(new ParcelFront(row, Direction.NORTH));
                linkSites.add(new ParcelFront(row, Direction.SOUTH));
            }
        }
        if (city.terrain.streetNetwork()) {
            // Interleave so dense center frontages cannot use the whole quadrant budget first.
            var combined = new ArrayList<ParcelFront>(sites.size() + linkSites.size());
            for (int i = 0; i < Math.max(sites.size(), linkSites.size()); i++) {
                if (i < linkSites.size()) combined.add(linkSites.get(i));
                if (i < sites.size()) combined.add(sites.get(i));
            }
            sites = combined;
        }
        // The industry ring goes first: the large yards cannot fit into residual cottage plots.
        int[] yards = new int[4];
        int industry = 0;
        for (var site : sites) {
            int quadrant = cityQuadrant(site.row());
            if (yards[quadrant] >= 4 || townRing(city.terrain, site.row().x(), site.row().z()) < 2) continue;
            if (tryIndustryYard(city, site, industry)) { yards[quadrant]++; industry++; }
        }
        if (city.terrain.openCity()) for (var row : city.mainRoads) {
            if (townRing(city.terrain, row.x(), row.z()) != 3 || pathHash(row.x(), row.z(), 1102) >= 10) continue;
            int quadrant = cityQuadrant(row);
            if (yards[quadrant] >= 4) continue;
            for (Direction front : Direction.Plane.HORIZONTAL) {
                if (tryIndustryYard(city, new ParcelFront(row, front), industry)) {
                    yards[quadrant]++;
                    industry++;
                    break;
                }
            }
        }
        int[] houses = new int[4];
        int[] parks = new int[4];
        for (var row : city.mainRoads) {
            if (pathHash(row.x(), row.z(), 812) < 7) {
                sites.add(new ParcelFront(row, Direction.NORTH));
                sites.add(new ParcelFront(row, Direction.SOUTH));
            }
        }
        for (var site : sites) {
            var row = site.row();
            if (insideCivicCourt(row.x(), row.z()) || city.wallDistance(row.x(), row.z()) > -16) continue;
            int quadrant = cityQuadrant(row);
            if (parks[quadrant] < (city.terrain.openCity() ? 8 : 5) && random.nextInt(5) == 0
                    && tryPocketGarden(city, site, townRing(city.terrain, row.x(), row.z()),
                            "city_cherry_court:" + quadrant + ":" + parks[quadrant])) {
                parks[quadrant]++;
                continue;
            }
            if (houses[quadrant] >= (city.terrain.settledCity() ? 90 : city.terrain.openCity() ? 56 : 42)) continue;
            int block = pathHash(city.floor.getX() + Math.floorDiv(row.x(), 52),
                    city.floor.getZ() + Math.floorDiv(row.z(), 43), 722);
            if (!city.terrain.settledCity() && city.terrain.openCity() && block < 27
                    && (city.terrain.streetNetwork() ? random.nextInt(4) == 0 : random.nextInt(4) != 0)) continue;
            Direction front = site.front().getAxis() == Direction.Axis.Z ? site.front()
                    : random.nextBoolean() ? Direction.NORTH : Direction.SOUTH;
            String house = LARGE_CITY_HOUSES.get(random.nextInt(LARGE_CITY_HOUSES.size()));
            // This is a building address only, not a population role.
            String role = "residential_lot:" + quadrant + ":" + houses[quadrant];
            int setback = city.terrain.openCity() ? 8 + random.nextInt(block < 56 ? 15 : 8) : 6 + random.nextInt(7);
            if (placeOrientedCollectorLot(city, row, front, setback, house, role)
                    || placeOrientedCollectorLot(city, row, front, 6, "barrel_cabin", role)
                    || placeOrientedCollectorLot(city, row, front.getOpposite(), 7, "barrel_cabin", role)) houses[quadrant]++;
        }
    }

    private record StreetPlot(int x, int z, Direction front, int order) {}

    /** Use the remaining road frontages, including streets that run alongside the water. */
    private static void fillStreetBlocks(Builder city) {
        var plots = new java.util.TreeMap<Long, List<StreetPlot>>();
        int radius = Math.abs(city.gate(true));
        // A denser survey is not a grid of houses: frontages and footprints still decide which sites survive.
        for (int z = -radius + 20; z <= radius - 20; z += 5) {
            for (int x = -radius + 20; x <= radius - 20; x += 5) {
                int hash = pathHash(x + city.floor.getX(), z + city.floor.getZ(), 1409);
                int px = x + hash % 5 - 2, pz = z + hash / 5 % 5 - 2;
                if (insideCivicCourt(px, pz) || city.wallDistance(px, pz) > -20
                        || !city.canReserve(px - 4, px + 4, pz - 4, pz + 4)
                        || !dryPad(city, px, pz, 4, 4, city.groundAt(px, pz), 5)) continue;
                Direction first = hash % 2 == 0 ? Direction.NORTH : Direction.SOUTH;
                for (Direction front : new Direction[]{first, first.getOpposite()}) {
                    if (!hasNearbyStreet(city, px, pz, front)) continue;
                    long block = ChunkPos.pack(Math.floorDiv(px, 46), Math.floorDiv(pz, 42));
                    plots.computeIfAbsent(block, unused -> new ArrayList<>()).add(new StreetPlot(px, pz, front, hash));
                }
            }
        }
        for (var entry : plots.entrySet()) {
            var sites = entry.getValue();
            sites.sort(Comparator.comparingInt(StreetPlot::order));
            int houses = 0, attempts = 0;
            boolean service = false;
            for (var plot : sites) {
                if (houses >= 7 || attempts++ >= 42) break;
                String address = "street_infill:" + plot.x() + ":" + plot.z();
                if (!service && Math.floorMod(entry.getKey().hashCode(), 3) == 0
                        && tryStreetPlot(city, plot, plot.order() % 2 == 0 ? "medieval_bakery" : "tea_house", address)) {
                    service = true;
                    continue;
                }
                String home = switch (plot.order() % 4) {
                    case 0 -> "cherry_farmhouse";
                    case 1 -> "hearth_cottage";
                    case 2 -> "sakura_cottage";
                    default -> "farm_cottage_1";
                };
                if (tryStreetPlot(city, plot, home, address)
                        || tryStreetPlot(city, plot, "barrel_cabin", address)) houses++;
            }
            if (houses > 0 || sites.isEmpty()) continue;
            for (var plot : sites.stream().limit(6).toList()) {
                var at = new TownFrontageRoutes.Cell(plot.x(), plot.z());
                if (tryPocketGarden(city, new ParcelFront(at, plot.front()), townRing(city.terrain, plot.x(), plot.z()),
                        "bank_courtyard:" + entry.getKey())) break;
            }
        }
    }

    private static boolean hasNearbyStreet(Builder city, int x, int z, Direction front) {
        for (int dz = 5; dz <= 29; dz += 2) for (int dx = -12; dx <= 12; dx += 2) {
            long key = ChunkPos.pack(x + dx, z + dz * front.getStepZ());
            if (city.streetWidths.getOrDefault(key, 0) >= 3 && city.connectedPavement.contains(key)) return true;
        }
        return false;
    }

    private static boolean tryStreetPlot(Builder city, StreetPlot plot, String name, String address) {
        var id = templateId("imported/" + name);
        var size = city.templatePlacer.size(id);
        if (size == null) return false;
        var rotation = rotationBetween(roadDistrictFront(city, name), plot.front());
        var lot = new DistrictLot(name, plot.x(), plot.z(), rotation, address);
        return placeDistrictLotAt(city, lot, false, id, size, plot.x(), plot.z(), rotation);
    }

    private static int cityQuadrant(TownFrontageRoutes.Cell row) {
        return (row.x() < 0 ? 0 : 2) + (row.z() < 0 ? 0 : 1);
    }

    private static final List<String> LARGE_CITY_HOUSES = List.of("cherry_farmhouse", "strawberry_cottage",
            "hearth_cottage", "barrel_cabin", "farm_cottage_1", "farm_cottage_2", "sakura_cottage", "medieval_residential");

    private static void buildContourNeighborhoods(Builder city, RandomSource random) {
        int parcel = 0;
        for (var route : city.terraceLinks) {
            var steps = route.steps();
            for (int i = 8 + random.nextInt(5); i < steps.size() - 7; i += 13 + random.nextInt(6)) {
                var cell = steps.get(i).cell();
                Direction front = random.nextBoolean() ? Direction.NORTH : Direction.SOUTH;
                if (random.nextInt(4) == 0 && tryPocketGarden(city, new ParcelFront(cell, front),
                        townRing(city.terrain, cell.x(), cell.z()), "terrace_court:" + parcel)) {
                    parcel++;
                    continue;
                }
                String house = DISTRICT_HOUSES.get(random.nextInt(DISTRICT_HOUSES.size()));
                String role = "district_home:" + parcel++;
                if (!placeOrientedCollectorLot(city, cell, front, 5 + random.nextInt(5), house, role))
                    placeOrientedCollectorLot(city, cell, front.getOpposite(), 5, "barrel_cabin", role);
            }
        }
        for (var route : city.collectors) {
            var steps = route.steps();
            for (int side : new int[]{-1, 1}) {
                for (int offset = 6 + random.nextInt(12); offset < steps.size() - 11;
                     offset += (city.terrain.civicCrossroads() ? 17 : 25) + random.nextInt(20), parcel++) {
                    var row = steps.get(offset).cell();
                    var from = steps.get(Math.max(0, offset - 5)).cell();
                    var to = steps.get(Math.min(steps.size() - 1, offset + 5)).cell();
                    var tangent = TownFrontageRoutes.facesToward(from, to);
                    if (tangent.isEmpty()) continue;
                    Direction direction = Direction.valueOf(tangent.getFirst().name());
                    Direction front = side < 0 ? direction.getClockWise() : direction.getCounterClockWise();
                    int setback = 8 + random.nextInt(9);
                    if (city.terrain.livedInTown()) {
                        // Alternate short clusters, small courts and deeper hillside lots.
                        int here = city.groundAt(row.x(), row.z());
                        int relief = Math.abs(here - city.groundAt(row.x() - 9 * front.getStepX(), row.z() - 9 * front.getStepZ()));
                        int cluster = pathHash(row.x() >> 4, row.z() >> 4, 818);
                        setback = cluster < 35 ? 5 + random.nextInt(5) : 10 + random.nextInt(12);
                        if (relief >= 3 && tryPocketGarden(city, new ParcelFront(row, front),
                                townRing(city.terrain, row.x(), row.z()), "slope_court:" + parcel)) continue;
                    }
                    if (random.nextInt(6) == 0 && placeOrientedCollectorLot(city, row, front, setback,
                            random.nextBoolean() ? "earth_tree_statue" : "jungle_pavilion", "district_park:" + parcel)) continue;
                    var variant = DISTRICT_HOUSES.get(random.nextInt(DISTRICT_HOUSES.size()));
                    var role = "district_home:" + parcel;
                    if (city.terrain.civicCrossroads() && front.getAxis() != Direction.Axis.Z) {
                        front = side < 0 ? Direction.NORTH : Direction.SOUTH;
                    }
                    if (!placeOrientedCollectorLot(city, row, front, setback, variant, role) && !variant.equals("barrel_cabin")) {
                        placeOrientedCollectorLot(city, row, front, setback, "barrel_cabin", role);
                    }
                }
            }
        }
    }

    private static boolean placeOrientedCollectorLot(Builder city, TownFrontageRoutes.Cell row, Direction front,
                                                      int setback, String name, String role) {
        Identifier id = templateId("imported/" + name);
        Vec3i size = city.templatePlacer.size(id);
        if (size == null) return false;
        Rotation rotation = rotationBetween(roadDistrictFront(city, name), front);
        boolean quarter = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        int width = quarter ? size.getZ() : size.getX(), depth = quarter ? size.getX() : size.getZ();
        int distance = (front.getAxis() == Direction.Axis.X ? width : depth) / 2 + setback;
        Direction along = front.getClockWise();
        for (int shift : new int[]{0, -6, 6}) {
            int x = row.x() - distance * front.getStepX() + along.getStepX() * shift;
            int z = row.z() - distance * front.getStepZ() + along.getStepZ() * shift;
            if (placeDistrictLotAt(city, new DistrictLot(name, x, z, rotation, role), false, id, size, x, z, rotation)) return true;
        }
        return false;
    }

    static int townRing(MarketTownHeightGrid terrain, int x, int z) {
        double wall = terrainWallDistance(terrain, x, z);
        if (wall <= 0) {
            if (Math.hypot(x * .83, z * .90) <= 117) return 1;
            return wall < -76 ? 2 : 3;
        }
        int gate = landscapeGate(terrain, z < 0);
        int distance = Math.abs(z) - Math.abs(gate);
        return distance <= fieldReach(terrain) ? 4 : distance <= outerBorderDistance(terrain) ? 5 : 6;
    }

    private static boolean inRing(Builder city, int ring, int x1, int x2, int z1, int z2) {
        for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
            if (townRing(city.terrain, x, z) != ring) return false;
        }
        return true;
    }

    private static boolean isCoreRole(String role) {
        return role != null && switch (role) {
            case "blacksmith", "innkeeper", "quartermaster", "baker", "gardener", "clerk", "steward", "captain", "priest" -> true;
            default -> false;
        };
    }

    private record ParcelFront(TownFrontageRoutes.Cell row, Direction front) {}

    private static List<ParcelFront> parcelFronts(Builder city, RandomSource random, boolean includeMain) {
        var fronts = new ArrayList<ParcelFront>();
        for (var route : city.collectors) {
            var steps = route.steps();
            for (int i = 4 + random.nextInt(5); i < steps.size() - 5; i += 10 + random.nextInt(6)) {
                var face = TownFrontageRoutes.facesToward(steps.get(i - 4).cell(), steps.get(i + 4).cell());
                if (face.isEmpty()) continue;
                var tangent = Direction.valueOf(face.getFirst().name());
                fronts.add(new ParcelFront(steps.get(i).cell(), tangent.getClockWise()));
                fronts.add(new ParcelFront(steps.get(i).cell(), tangent.getCounterClockWise()));
            }
        }
        if (includeMain) for (var row : city.mainRoads) {
            if (Math.abs(row.x()) > 90 || Math.abs(row.z()) > 147 || pathHash(row.x(), row.z(), 602) >= 2) continue;
            for (var direction : Direction.Plane.HORIZONTAL) fronts.add(new ParcelFront(row, direction));
        }
        for (int i = fronts.size() - 1; i > 0; i--) java.util.Collections.swap(fronts, i, random.nextInt(i + 1));
        return fronts;
    }

    private static void buildCivicFunctions(Builder city, RandomSource random) {
        var fronts = parcelFronts(city, random, true);
        for (DistrictLot lot : DISTRICT_LOTS) {
            if (!isCoreRole(lot.role())) continue;
            int attempts = 0;
            for (var site : fronts) {
                if (townRing(city.terrain, site.row().x(), site.row().z()) != 1) continue;
                if (placeOrientedCollectorLot(city, site.row(), site.front(), 10, lot.name(), lot.role()) || ++attempts == 140) break;
            }
        }
    }

    private static void buildExchangeAnnex(Builder city, RandomSource random) {
        var sites = parcelFronts(city, random, true);
        for (var site : sites) {
            if (site.row().x() < 6 || townRing(city.terrain, site.row().x(), site.row().z()) != 1) continue;
            if (placeOrientedCollectorLot(city, site.row(), site.front(), 9, "civic_exchange", "exchange_annex")) return;
        }
    }

    private static void buildSixRingDistricts(Builder city, RandomSource random) {
        int home = 0, park = 0, industry = 0;
        for (var site : parcelFronts(city, random, false)) {
            var row = site.row();
            var front = site.front();
            int ring = townRing(city.terrain, row.x() - 20 * front.getStepX(), row.z() - 20 * front.getStepZ());
            if (ring == 3 && industry < 21) {
                if (tryIndustryYard(city, site, industry)) industry++;
                continue;
            }
            if (ring != 2 || home >= 85) continue;
            if (random.nextInt(5) == 0 && tryPocketGarden(city, site, 2, "district_park:" + park)) {
                park++;
                continue;
            }
            String variant = DISTRICT_HOUSES.get(random.nextInt(DISTRICT_HOUSES.size()));
            // Keep some houses unstaffed; denser buildings should not multiply entity tick cost.
            String role = (home & 1) == 0 ? "district_home:" + home : "residential_lot:" + home;
            if (placeOrientedCollectorLot(city, row, front, 6 + random.nextInt(4), variant, role)
                    || placeOrientedCollectorLot(city, row, front, 6, "barrel_cabin", role)) home++;
        }
        // Fill the largest civic gaps first, not the busiest strip beside one road.
        int garden = 0;
        var fronts = parcelFronts(city, random, true);
        var centers = new ArrayList<TownFrontageRoutes.Cell>();
        for (int spacing : new int[]{24, 14}) for (var site : fronts) {
            var row = site.row();
            if (garden >= 25 || townRing(city.terrain, row.x(), row.z()) != 1) continue;
            if (centers.stream().anyMatch(c -> Math.abs(c.x() - row.x()) + Math.abs(c.z() - row.z()) < spacing)) continue;
            if (tryPocketGarden(city, site, 1, "civic_garden:" + garden)) { centers.add(row); garden++; }
        }
    }

    private static void fillNeighborhoodGaps(Builder city, RandomSource random) {
        var occupied = new ArrayList<TownFrontageRoutes.Cell>();
        int attempts = 0;
        for (var site : parcelFronts(city, random, true)) {
            var row = site.row();
            int ring = townRing(city.terrain, row.x(), row.z());
            if (ring != 1 && ring != 2 || insideCivicCourt(row.x(), row.z())
                    || occupied.stream().anyMatch(other -> Math.abs(other.x() - row.x()) + Math.abs(other.z() - row.z()) < 22)) {
                continue;
            }
            if (++attempts > 70 || occupied.size() >= 18) break;
            int index = occupied.size();
            Direction facing = site.front().getAxis() == Direction.Axis.Z ? site.front()
                    : (random.nextBoolean() ? Direction.NORTH : Direction.SOUTH);
            boolean placed = ring == 2 && placeOrientedCollectorLot(city, row, facing, 6 + random.nextInt(7),
                    random.nextBoolean() ? "cherry_farmhouse" : "barrel_cabin", "district_home:" + (1000 + index));
            if (!placed) placed = tryPocketGarden(city, site, ring, "street_courtyard:" + index);
            if (placed) occupied.add(row);
        }
    }

    private static void fillCivicGaps(Builder city, RandomSource random) {
        int gardens = 0;
        var placed = new ArrayList<TownFrontageRoutes.Cell>();
        for (var site : parcelFronts(city, random, true)) {
            if (gardens >= (city.terrain.civicCrossroads() ? 16 : 8)) break;
            var row = site.row();
            if (townRing(city.terrain, row.x(), row.z()) != 1
                    || city.terrain.civicCrossroads() && insideCivicCourt(row.x(), row.z()) || placed.stream().anyMatch(other ->
                    Math.abs(other.x() - row.x()) + Math.abs(other.z() - row.z()) < 21)) continue;
            if (tryPocketGarden(city, site, 1, "civic_garden:" + gardens)) {
                placed.add(row);
                gardens++;
            }
        }
    }

    private static boolean tryPocketGarden(Builder city, ParcelFront site, int ring, String role) {
        Direction toward = site.front();
        for (int distance : new int[]{11, 15, 20}) {
            int x = site.row().x() - toward.getStepX() * distance;
            int z = site.row().z() - toward.getStepZ() * distance;
            int r = 3;
            if (!city.canReserve(x - r, x + r, z - r, z + r) || !inRing(city, ring, x - r, x + r, z - r, z + r)) continue;
            int y = city.groundAt(x, z);
            if (!dryPad(city, x, z, r, r, y, city.terrain.largeCity() ? 10 : 3)) continue;
            var route = city.planFrontageAtLevel(new TownFrontageRoutes.Cell(x + 4 * toward.getStepX(), z + 4 * toward.getStepZ()),
                    2 * (y + 1), toward, 23, x - r, x + r, z - r, z + r, 1);
            if (route == null) continue;
            city.reserve(x - r, x + r, z - r, z + r);
            city.commitFrontage(route);
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                boolean bed = Math.abs(dx) >= 2 && Math.abs(dz) >= 2;
                city.earthwork(x + dx, z + dz, y, 3, (bed ? Blocks.GRASS_BLOCK : Blocks.ANDESITE).defaultBlockState());
                if (bed) city.setAtLevel(x + dx, y + 1, z + dz,
                        (pathHash(x + dx, z + dz, 631) < 50 ? Blocks.ALLIUM : Blocks.AZURE_BLUET).defaultBlockState());
            }
            city.setAtLevel(x, y + 1, z, Blocks.MOSSY_STONE_BRICK_WALL.defaultBlockState());
            city.setAtLevel(x, y + 2, z, Blocks.LANTERN.defaultBlockState());
            if (role.startsWith("city_cherry_court:")) {
                // Keep the lamp, but place the tree over a separate planted corner.
                buildSmallTree(city, x + 2, z + 2, y, true);
            }
            city.setter.npcPost(role, city.floor.offset(x, y + 1, z));
            return true;
        }
        return false;
    }

    private static boolean dryPad(Builder city, int x, int z, int rx, int rz, int y, int slope) {
        for (int dx = -rx; dx <= rx; dx++) for (int dz = -rz; dz <= rz; dz++) {
            if (city.waterDepth(x + dx, z + dz) != 0 || Math.abs(city.groundAt(x + dx, z + dz) - y) > slope) return false;
        }
        return true;
    }

    private static boolean tryIndustryYard(Builder city, ParcelFront site, int index) {
        int kind = index % 3;
        int rx = kind == 1 ? 10 : 8, rz = kind == 0 ? 11 : 8;
        for (int setback : city.terrain.largeCity() ? new int[]{15, 21, 28, 38, 48} : new int[]{15, 21, 28}) {
            int x = site.row().x() - site.front().getStepX() * setback;
            int z = site.row().z() - site.front().getStepZ() * setback;
            if (!city.canReserve(x - rx - 1, x + rx + 1, z - rz - 2, z + rz + 1)
                    || !inRing(city, 3, x - rx, x + rx, z - rz, z + rz)) continue;
            int y = city.sampleGround(x - rx, x + rx, z - rz, z + rz);
            if (!dryPad(city, x, z, rx, rz, y, city.terrain.largeCity() ? 13 : 4)) continue;
            var route = city.planFrontageAtLevel(new TownFrontageRoutes.Cell(x, z - rz - 1), 2 * (y + 1),
                    Direction.NORTH, city.terrain.largeCity() ? 64 : 35, x - rx, x + rx, z - rz, z + rz, 1, !city.terrain.largeCity());
            if (route == null) continue;
            buildProductionYard(city, x, z, y, rx, rz, kind, index);
            city.commitFrontage(route);
            city.setter.npcPost("industry_yard:" + index, city.floor.offset(x, y + 1, z));
            return true;
        }
        return false;
    }

    private static void buildAdaptiveNeighborhoods(Builder city, RandomSource random) {
        for (int index = 0; index < city.collectors.size(); index++) {
            var steps = city.collectors.get(index).steps();
            for (int lane = 0; lane < 2; lane++) {
                for (int offset = 8; offset < steps.size() - 23; offset += 32) {
                    var row = steps.get(offset).cell();
                    int flank = lane == 0 ? -1 : 1;
                    int parcel = index * 20 + lane * 10 + (offset - 8) / 32;
                    boolean park = lane == 0 && (index + offset / 32) % 3 == 0;
                    // Keep larger green spaces at the civic/residential transition. Smaller homes fill the remaining blocks.
                    if (park) {
                        String name = parcel % 2 == 0 ? "earth_tree_statue" : "jungle_pavilion";
                        if (placeCollectorLot(city, row, flank, name, "district_park:" + parcel)) continue;
                        if (placeCollectorLot(city, row, flank, "jungle_pavilion", "district_park:" + parcel)) continue;
                    }
                    String home = "district_home:" + parcel;
                    String variant = DISTRICT_HOUSES.get(random.nextInt(DISTRICT_HOUSES.size()));
                    if (!placeCollectorLot(city, row, flank, variant, home)) {
                        placeCollectorLot(city, row, flank, "barrel_cabin", home);
                    }
                }
            }
        }
    }

    private static boolean placeCollectorLot(Builder city, TownFrontageRoutes.Cell row, int flank, String name, String role) {
        Identifier id = templateId("imported/" + name);
        Vec3i size = city.templatePlacer.size(id);
        if (size == null) return false;
        Direction front = flank > 0 ? Direction.NORTH : Direction.SOUTH;
        Rotation rotation = rotationBetween(roadDistrictFront(city, name), front);
        int depth = (rotation == Rotation.NONE || rotation == Rotation.CLOCKWISE_180) ? size.getZ() : size.getX();
        for (int shift : new int[]{0, -7, 7}) {
            int x = row.x() + shift, z = row.z() + flank * (depth / 2 + 10);
            if (placeDistrictLotAt(city, new DistrictLot(name, x, z, rotation, role), false, id, size, x, z, rotation)) return true;
        }
        return false;
    }

    private static void buildOuterNeighborhoods(Builder city, RandomSource random) {
        String[] houses = {"barrel_cabin", "hearth_cottage", "farm_cottage_1", "farm_cottage_2", "medieval_field_cottage"};
        for (int side : new int[]{-1, 1}) {
            for (int i = 0; i < 9; i++) {
                int x = side * (91 + random.nextInt(34));
                int z = -142 + i * 36 + random.nextInt(19) - 9;
                String home = "home:" + (CITY_HOUSEHOLDS + 2 * FARM_GROUPS + (side < 0 ? 0 : 9) + i);
                String house = houses[random.nextInt(houses.length)];
                if (city.terrain.repairLayout() && house.equals("medieval_field_cottage")) house = "strawberry_cottage";
                if (city.terrain.civicLayout()) {
                    String variant = neighborhoodVariant(city, x, z, 619);
                    if (variant != null && placeDistrictLot(city, new DistrictLot(variant, x, z, Rotation.NONE,
                            variant.equals("jungle_pavilion") ? null : home), false)) continue;
                }
                Rotation rotation = Rotation.values()[random.nextInt(Rotation.values().length)];
                placeDistrictLot(city, new DistrictLot(house, x, z, rotation, home), false);
            }
        }
    }

    private static void buildProductionBelt(Builder city, RandomSource random) {
        int industry = 0;
        for (int side : new int[]{-1, 1}) {
            for (int band = 0; band < 6; band++, industry++) {
                int z = -156 + band * 61;
                int kind = band % 3;
                for (int shift : new int[]{0, 16, -16, 30, -30}) {
                    int cx = side * (153 + random.nextInt(16));
                    int cz = z + shift;
                    int rx = kind == 1 ? 10 : 8;
                    int rz = kind == 0 ? 11 : 8;
                    int y = city.sampleGround(cx - rx, cx + rx, cz - rz, cz + rz);
                    if (!city.insideWallFootprint(cx - rx, cx + rx, cz - rz, cz + rz)
                            || !city.canReserve(cx - rx, cx + rx, cz - rz, cz + rz)) continue;
                    boolean suitable = true;
                    for (int dx = -rx; dx <= rx; dx += 3) {
                        for (int dz = -rz; dz <= rz; dz += 3) {
                            if (city.waterDepth(cx + dx, cz + dz) > 0 || Math.abs(city.groundAt(cx + dx, cz + dz) - y) > 4) {
                                suitable = false;
                            }
                        }
                    }
                    if (!suitable) continue;
                    var access = new Frontage(cx, cz - rz - 1, y);
                    var connection = city.terrain.connectedFrontages()
                            ? city.planFrontageAtLevel(new TownFrontageRoutes.Cell(access.x(), access.z()), 2 * (y + 1),
                                    Direction.NORTH, city.terrain.adaptiveLayout() ? 38 : 140, cx - rx, cx + rx, cz - rz, cz + rz,
                                    1, city.terrain.adaptiveLayout()) : null;
                    if (city.terrain.connectedFrontages() && connection == null) continue;
                    buildProductionYard(city, cx, cz, y, rx, rz, kind, industry);
                    if (connection != null) city.commitFrontage(connection);
                    else city.connectToRoad(access.x(), access.z(), 65, y);
                    break;
                }
            }
        }
    }

    private static void buildProductionYard(Builder city, int cx, int cz, int y, int rx, int rz, int kind, int industry) {
        for (int dx = -rx; dx <= rx; dx++) {
            for (int dz = -rz; dz <= rz; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                boolean edge = Math.abs(dx) == rx || Math.abs(dz) == rz;
                boolean walkway = Math.abs(dx) <= 1 || edge;
                Block surface = walkway ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK;
                if (kind == 0 && !walkway) {
                    boolean canal = Math.abs(dx) == 5;
                    surface = canal ? Blocks.WATER : Math.abs(Math.abs(dx) - 5) == 1 ? Blocks.MUD_BRICKS : Blocks.FARMLAND;
                }
                BlockState floor = surface.defaultBlockState();
                if (surface == Blocks.FARMLAND) floor = floor.setValue(FarmlandBlock.MOISTURE, 7);
                city.earthwork(x, z, y, 3, floor);
                if (surface == Blocks.FARMLAND) city.setAtLevel(x, y + 1, z,
                        dx < 0 ? Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7)
                                : Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, 7));
                if (kind == 1 && dz == -rz && dx == 0) {
                    city.setAtLevel(x, y + 1, z, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
                } else if (edge && (kind == 1 || Math.abs(dx) > 1 || dz != -rz)) {
                    city.setAtLevel(x, y + 1, z, Blocks.OAK_FENCE.defaultBlockState());
                }
                if (kind == 2 && Math.abs(dx) >= 3 && !edge && pathHash(x, z, 63) < 24) {
                    city.setAtLevel(x, y + 1, z, Blocks.OXEYE_DAISY.defaultBlockState());
                }
            }
        }
        city.reserve(cx - rx, cx + rx, cz - rz, cz + rz);
        placeLowStreetLantern(city, cx - 2, cz - rz - 1, y);
        placeLowStreetLantern(city, cx + 2, cz - rz - 1, y);
        city.setter.sign(city.floor.offset(cx + 3, y + 1, cz - rz - 1), new String[]{
                switch (kind) { case 0 -> "城内菜圃"; case 1 -> "城内牧栏"; default -> "樱花蜂场"; }});
        if (kind == 0) {
            city.setAtLevel(cx + 1, y + 1, cz - rz + 2, Blocks.COMPOSTER.defaultBlockState());
            city.setter.npcPost("garden_farmer:" + industry, city.floor.offset(cx, y + 1, cz - rz + 2));
        } else if (kind == 1) {
            for (int i = 0; i < 6; i++) {
                int x = cx + (i < 3 ? -4 : 4);
                int z = cz + (i % 3 - 1) * 3;
                city.setter.npcPost("pasture:" + (industry * 6 + i), city.floor.offset(x, y + 1, z));
            }
            if (city.terrain.workingNeighborhoods()) {
                city.setter.npcPost("herder:" + industry, city.floor.offset(cx - 3, y + 1, cz - rz - 1));
            }
            city.setAtLevel(cx - 5, y + 1, cz + rz - 2, Blocks.HAY_BLOCK.defaultBlockState());
            city.setAtLevel(cx + 5, y + 1, cz + rz - 2, Blocks.CAULDRON.defaultBlockState());
        } else {
            for (int dx : new int[]{-5, 5}) for (int dz : new int[]{-3, 3}) {
                city.setAtLevel(cx + dx, y + 1, cz + dz, Blocks.BEEHIVE.defaultBlockState());
                city.setter.npcPost("apiary:" + (industry * 4 + (dx < 0 ? 0 : 2) + (dz < 0 ? 0 : 1)),
                        city.floor.offset(cx + dx, y + 2, cz + dz + 1));
            }
            if (city.terrain.workingNeighborhoods()) {
                city.setter.npcPost("beekeeper:" + industry, city.floor.offset(cx - 4, y + 1, cz - 3));
            }
            buildSmallTree(city, cx - 5, cz, y, true);
            buildSmallTree(city, cx + 5, cz, y, true);
        }
    }

    private static void lightDistrictBuilding(Builder city, List<BlockPos> footprint, BlockPos anchor,
                                               Vec3i size, Rotation rotation, Mirror mirror, boolean civic) {
        Set<Long> columns = new HashSet<>();
        for (BlockPos column : footprint) columns.add(ChunkPos.pack(column.getX(), column.getZ()));
        List<BlockPos> lights = new ArrayList<>();
        int spacing = civic ? 8 : 12;
        for (BlockPos column : footprint) {
            if (lights.stream().anyMatch(light -> light.distSqr(column.atY(0)) < spacing * spacing)) continue;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos neighbor = column.relative(side);
                if (columns.contains(ChunkPos.pack(neighbor.getX(), neighbor.getZ()))) continue;
                BlockPos world = anchor.offset(districtLocal(neighbor, size, rotation, mirror));
                int x = world.getX() - city.floor.getX();
                int z = world.getZ() - city.floor.getZ();
                if (!city.canDecorateGap(x, z) || city.waterDepth(x, z) > 0) continue;
                int y = city.groundAt(x, z);
                city.earthwork(x, z, y, 3, Blocks.STONE_BRICKS.defaultBlockState());
                placeLowStreetLantern(city, x, z, y);
                city.setter.lightIfOpen(world.atY(city.floor.getY() + y + 3));
                lights.add(column.atY(0));
                break;
            }
        }
        if (civic) {
            for (int x : new int[]{11, 17, 23, 30, 36}) for (int z = 12; z <= 78; z += 6) {
                BlockPos light = anchor.offset(districtLocal(new BlockPos(x, 4, z), size, rotation, mirror));
                city.setter.lightIfOpen(light);
                city.setter.lightIfOpen(light.above(7));
            }
        }
    }

    private static boolean selectDistrictBlueprint(Builder city, DistrictLot lot) {
        return switch (lot.name()) {
            case "airship_short_wing", "airship_station_tower", "azure_house", "watchtower_cottage",
                 "grand_medieval_tavern", "leviathan_lighthouse", "sculk_temple" -> false;
            case "grand_guild_warehouse", "azure_cherry_manor" ->
                    pathHash(city.floor.getX(), city.floor.getZ(), lot.name().hashCode()) < 45;
            default -> true;
        };
    }

    private static DistrictLot variedDistrictLot(Builder city, DistrictLot lot) {
        int key = pathHash(city.floor.getX() + lot.x(), city.floor.getZ() + lot.z(), lot.name().hashCode());
        Rotation rotation = lot.rotation();
        if (city.terrain.civicCrossroads() && isResidentialLot(lot)) {
            rotation = rotationBetween(roadDistrictFront(city, lot.name()), key % 2 == 0 ? Direction.NORTH : Direction.SOUTH);
        } else if (!city.terrain.connectedFrontages() && key < 44) rotation = rotation.getRotated(key < 22 ? Rotation.CLOCKWISE_90 : Rotation.COUNTERCLOCKWISE_90);
        return new DistrictLot(lot.name(), lot.x() + key % 13 - 6, lot.z() + key / 7 - 7,
                rotation, lot.role(), lot.npcX(), lot.npcY(), lot.npcZ());
    }

    private static boolean isExchangeHall(String name) {
        return name.equals("trading_hall") || name.equals("guild_hall");
    }

    private static boolean isResidentialLot(DistrictLot lot) {
        String role = lot.role();
        return DISTRICT_HOUSES.contains(lot.name()) || switch (lot.name()) {
            case "medieval_residential", "medieval_field_cottage", "sakura_cottage" -> true;
            default -> role != null && (role.startsWith("home:") || role.startsWith("district_home:")
                    || role.startsWith("farm_home:") || role.startsWith("residential_lot:"));
        };
    }

    private static boolean placeDistrictLot(Builder city, DistrictLot lot, boolean farm) {
        Identifier id = templateId("imported/" + lot.name());
        Vec3i size = city.templatePlacer.size(id);
        if (size == null) {
            return false;
        }
        for (int[] shift : farm ? List.of(new int[]{0, 0}) : districtLotShifts(lot)) {
            int cx = lot.x() + shift[0], cz = lot.z() + shift[1];
            if (city.terrain.connectedFrontages() && !isExchangeHall(lot.name())) {
                var faces = city.roadFacingOptions(cx, cz);
                if (city.terrain.civicCrossroads() && isResidentialLot(lot)) {
                    faces = faces.stream().filter(face -> face.getAxis() == Direction.Axis.Z).toList();
                }
                for (Direction face : faces) {
                    if (placeDistrictLotAt(city, lot, farm, id, size, cx, cz,
                            rotationBetween(roadDistrictFront(city, lot.name()), face))) return true;
                }
            } else if (placeDistrictLotAt(city, lot, farm, id, size, cx, cz,
                    city.terrain.civicCrossroads() && isResidentialLot(lot)
                            ? rotationBetween(roadDistrictFront(city, lot.name()), (lot.x() + lot.z()) % 2 == 0 ? Direction.NORTH : Direction.SOUTH)
                            : lot.rotation())) {
                return true;
            }
        }
        return false;
    }

    private static Direction districtFront(String name, boolean finished) {
        return switch (name) {
            case "bandel_tavern", "medieval_bakery", "sakura_cottage", "farm_windmill_2" -> Direction.NORTH;
            case "medieval_field_cottage", "crying_creeper_temple", "sculk_temple", "leviathan_lighthouse" -> Direction.EAST;
            case "grand_medieval_tavern", "hearth_cottage", "farm_cottage_2" -> Direction.WEST;
            case "farm_windmill_3" -> finished ? Direction.EAST : Direction.SOUTH;
            case "airship_station_tower" -> finished ? Direction.WEST : Direction.SOUTH;
            default -> Direction.SOUTH;
        };
    }

    record BlueprintOutlet(BlockPos foot, Direction outward) {}

    /** The outer end of a built path, where the road must join, not the door block. */
    static BlueprintOutlet r5DistrictOutlet(String name) {
        return switch (name) {
            case "medieval_bakery" -> new BlueprintOutlet(new BlockPos(0, 1, 6), Direction.WEST);
            case "cherry_pond" -> new BlueprintOutlet(new BlockPos(8, 4, 20), Direction.SOUTH);
            case "sakura_cottage" -> new BlueprintOutlet(new BlockPos(1, 2, 16), Direction.WEST);
            case "barrel_cabin" -> new BlueprintOutlet(new BlockPos(5, 1, 0), Direction.NORTH);
            case "farm_windmill_1" -> new BlueprintOutlet(new BlockPos(15, 2, 22), Direction.SOUTH);
            default -> null;
        };
    }

    private static Direction roadDistrictFront(Builder city, String name) {
        BlueprintOutlet outlet = city.terrain.largeCity() ? TownBlueprintCatalog.outlet(name, city.terrain.openCity())
                : city.terrain.civicCrossroads() ? r5DistrictOutlet(name) : null;
        if (outlet != null) return outlet.outward();
        if (city.terrain.civicLayout()) {
            switch (name) {
                case "town_hall", "cherry_farmhouse", "sculk_temple" -> { return Direction.WEST; }
                case "barrel_cabin" -> { return Direction.NORTH; }
                case "civic_exchange", "cattle_barn", "strawberry_cottage", "jungle_pavilion" -> { return Direction.EAST; }
                case "earth_tree_statue" -> { return Direction.SOUTH; }
            }
        }
        if (city.terrain.connectedFrontages()) {
            if (name.equals("medieval_grand_warehouse")) return Direction.WEST;
            if (name.equals("grand_guild_warehouse")) return Direction.EAST;
        }
        return districtFront(name, city.terrain.finishedRoads());
    }

    private static boolean placeDistrictLotAt(Builder city, DistrictLot lot, boolean farm, Identifier id, Vec3i size,
                                               int cx, int cz, Rotation rotation) {
        return placeDistrictLotAt(city, lot, farm, id, size, cx, cz, rotation, Mirror.NONE);
    }

    private static boolean placeDistrictLotAt(Builder city, DistrictLot lot, boolean farm, Identifier id, Vec3i size,
                                               int cx, int cz, Rotation rotation, Mirror mirror) {
        boolean quarterTurn = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        int width = quarterTurn ? size.getZ() : size.getX();
        int depth = quarterTurn ? size.getX() : size.getZ();
        Direction baseFront = roadDistrictFront(city, lot.name());
        Direction front = rotation.rotate(city.terrain.civicCrossroads() ? mirror.mirror(baseFront) : baseFront);
        if (city.terrain.civicCrossroads() && (isResidentialLot(lot) || city.terrain.largeCity() && TownBlueprintCatalog.residence(id)) && front.getAxis() != Direction.Axis.Z) return false;
        int x1 = cx - width / 2;
        int z1 = cz - depth / 2;
        int x2 = x1 + width - 1;
        int z2 = z1 + depth - 1;
        boolean annex = "exchange_annex".equals(lot.role());
        boolean civicBuilding = lot.name().equals("town_hall") || lot.name().equals("civic_exchange") && !annex;
        boolean streetInfill = lot.role() != null && lot.role().startsWith("street_infill:");
        if (streetInfill) {
            int natural = city.sampleGround(x1, x2, z1, z2);
            for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
                if (insideCivicCourt(x, z) || city.wallDistance(x, z) > -13 || city.waterDepth(x, z) != 0
                        || Math.abs(city.groundAt(x, z) - natural) > 5) return false;
            }
        }
        if (city.terrain.sixRings()) {
            int ring = farm ? 4 : civicBuilding || annex || isCoreRole(lot.role()) ? 1 : 2;
            if (!inRing(city, ring, x1, x2, z1, z2)) return false;
        }
        int top = city.sampleGround(x1, x2, z1, z2) - buriedTerrainLayers(lot.name());
        if (civicBuilding) {
            top = marketSquareFloor(city.terrain) - city.floor.getY() - (lot.name().equals("town_hall") ? 2 : 0);
        }
        if (city.landscaped() && isExchangeHall(lot.name())) {
            top = marketSquareFloor(city.terrain) - city.floor.getY() - 2;
        }
        List<BlockPos> footprint = city.landscaped() ? city.templatePlacer.occupiedColumns(id) : List.of();
        if (Math.max(Math.max(Math.abs(x1), Math.abs(x2)), Math.max(Math.abs(z1), Math.abs(z2))) > city.terrain.extent()
                || (footprint.isEmpty() ? !city.canReserve(x1 - 1, x2 + 1, z1 - 1, z2 + 1)
                        : footprint.stream().map(column -> districtLocal(column, size, rotation, mirror)).anyMatch(column ->
                                !city.canReserve(x1 + column.getX(), x1 + column.getX(),
                                        z1 + column.getZ(), z1 + column.getZ())))
                || city.terrain.farmApproaches() && !farm && !city.insideWallFootprint(x1, x2, z1, z2)
                || farm && city.terrain.openCity() && !inRuralBelt(city.terrain, x1, x2, z1, z2)
                || farm && !city.farmSite(x1, x2, z1, z2,
                        city.terrain.settledCity() ? top + buriedTerrainLayers(lot.name()) : top,
                        city.terrain.settledCity() && lot.role() != null && lot.role().startsWith("rural_service:") ? 10
                                : city.terrain.settledCity() && lot.name().equals("barrel_cabin") ? 9 : 7)
                || !farm && !civicBuilding && !isExchangeHall(lot.name()) && !lot.name().equals("medieval_bridge")
                && !city.buildableDistrictLot(lot, x1, x2, z1, z2, top)) {
            return false;
        }
        int entryGround = top + buriedTerrainLayers(lot.name());
        int entryX = front == Direction.EAST ? x2 + 2 : front == Direction.WEST ? x1 - 2 : cx;
        int entryZ = front == Direction.SOUTH ? z2 + 2 : front == Direction.NORTH ? z1 - 2 : cz;
        BlockPos door = city.terrain.finishedRoads() ? finishedDistrictDoor(lot.name()) : districtDoor(lot.name());
        if (city.terrain.civicLayout()) {
            door = switch (lot.name()) {
                case "town_hall" -> new BlockPos(7, 3, 14);
                case "civic_exchange" -> new BlockPos(39, 1, 12);
                case "cattle_barn" -> new BlockPos(66, 1, 28);
                case "cherry_farmhouse" -> new BlockPos(4, 1, 5);
                case "strawberry_cottage" -> new BlockPos(13, 1, 9);
                case "jungle_pavilion" -> new BlockPos(9, 2, 6);
                case "earth_tree_statue" -> new BlockPos(6, 1, 12);
                default -> door;
            };
        }
        if (city.terrain.connectedFrontages()) {
            door = switch (lot.name()) {
                case "azure_cherry_manor" -> new BlockPos(15, 2, 20);
                // Open loading bays and garden paths; do not pave through the decorative rear walls.
                case "medieval_grand_warehouse" -> new BlockPos(5, 1, 13);
                case "grand_guild_warehouse" -> new BlockPos(18, 1, 29);
                case "cherry_pond" -> new BlockPos(10, 4, 17);
                default -> door;
            };
        }
        BlueprintOutlet outlet = city.terrain.largeCity() ? TownBlueprintCatalog.outlet(lot.name(), city.terrain.openCity())
                : city.terrain.civicCrossroads() ? r5DistrictOutlet(lot.name()) : null;
        if (outlet != null) door = outlet.foot();
        BlockPos rotatedDoor = door == null ? null : districtLocal(door, size, rotation, mirror);
        if (rotatedDoor != null) {
            if (front.getAxis() == Direction.Axis.Z) entryX = x1 + rotatedDoor.getX();
            if (front.getAxis() == Direction.Axis.X) entryZ = z1 + rotatedDoor.getZ();
            if (city.landscaped()) entryGround = top + rotatedDoor.getY() - 1;
        }
        AuthoredEntrance authored = city.terrain.civicCrossroads() && rotatedDoor != null
                ? city.templatePlacer.authoredEntrance(id, size, rotation, mirror, rotatedDoor, front) : null;
        if (authored != null) {
            int inset = (entryX - x1 - rotatedDoor.getX()) * front.getStepX()
                    + (entryZ - z1 - rotatedDoor.getZ()) * front.getStepZ();
            int extra = Math.max(0, authored.length() + 1 - inset);
            entryX += extra * front.getStepX();
            entryZ += extra * front.getStepZ();
        }
        int entryLevel = authored == null ? 2 * (entryGround + 1) : 2 * top + authored.level();
        entryGround = TownRoadGrades.pavementY(entryLevel);
        if (city.terrain.sixRings() && !civicBuilding && !annex && !isCoreRole(lot.role())
                && townRing(city.terrain, entryX, entryZ) != (farm ? 4 : 2)) return false;
        Frontage entry = new Frontage(entryX, entryZ, entryGround);
        TownFrontageRoutes.Route connection = null;
        boolean collectorAccess = city.terrain.adaptiveLayout() && !farm && !civicBuilding && (!city.terrain.sixRings() || !annex && !isCoreRole(lot.role()));
        int halfWidth = !city.terrain.civicCrossroads() && city.terrain.civicLayout() && !collectorAccess
                ? districtStreetHalfWidth(city, lot) : 1;
        if (city.terrain.connectedFrontages() && !civicBuilding) {
            if (rotatedDoor == null || (authored == null ? !city.clearEntranceEdge(entry, front)
                    : city.waterDepth(entry.x(), entry.z()) > 0)) return false;
            connection = city.planFrontageAtLevel(new TownFrontageRoutes.Cell(entry.x(), entry.z()), entryLevel,
                    front, streetInfill ? 29 : collectorAccess ? (city.terrain.largeCity() ? 52 : 38)
                            : farm ? (city.terrain.openCity() ? 34 : 105) : city.terrain.sixRings() ? 68 : 140,
                    x1, x2, z1, z2, halfWidth, collectorAccess && !city.terrain.largeCity());
            if (streetInfill) connection = city.fitDistrictGrade(connection, 5);
            if (connection == null) return false;
        }
        if (city.terrain.streetNetwork() && authored != null) {
            var cross = front.getClockWise();
            int dx = x1 + rotatedDoor.getX(), dz = z1 + rotatedDoor.getZ();
            int distance = Math.abs(dx - entryX) + Math.abs(dz - entryZ);
            for (int step = 0; step < distance; step++) for (int offset = -1; offset <= 1; offset++) {
                int x = dx + step * front.getStepX() + offset * cross.getStepX();
                int z = dz + step * front.getStepZ() + offset * cross.getStepZ();
                if (city.pavedGrounds.containsKey(ChunkPos.pack(x, z))) return false;
            }
        }
        if (footprint.isEmpty()) city.reserve(x1 - 1, x2 + 1, z1 - 1, z2 + 1);
        else for (BlockPos column : footprint) {
            BlockPos local = districtLocal(column, size, rotation, mirror);
            int x = x1 + local.getX();
            int z = z1 + local.getZ();
            city.reserve(x, x, z, z);
        }
        if (lot.name().equals("medieval_bridge")) {
            for (int x = x1; x <= x2; x++) {
                for (int z = z1; z <= z2; z++) {
                    city.setter.clearAbove(city.floor.getX() + x, city.floor.getY() + top + 2, city.floor.getZ() + z);
                }
            }
        } else {
            city.prepareDistrictFooting(id, size, rotation, mirror, x1, z1, top);
        }
        if (city.terrain.connectedFrontages() && !city.terrain.civicLayout()) {
            // Prepare the approach before placing the blueprint so recesses keep their authored walls and roof.
            connectDistrictDoor(city, x1, z1, top, rotatedDoor, front, entryX, entryZ, entryGround, lot.name());
        }
        BlockPos anchor = city.floor.offset(x1, top, z1);
        city.templatePlacer.place(id, anchor, rotation, mirror, city.bounds,
                RandomSource.create(city.floor.asLong() ^ anchor.asLong() ^ id.hashCode()));
        if (city.terrain.adaptiveLayout() && lot.name().equals("civic_exchange")) {
            if (!city.terrain.civicCrossroads() || (cx > 0) == (cz < CROSS_MARKET_Z)) {
                planExchangeWorkers(city, anchor, size, rotation, mirror, annex || cx >= 0 ? "east" : "west");
            }
        }
        var building = new BoundingBox(x1, 0, z1, x2, size.getY(), z2);
        city.registerBuilding(building);
        if (city.landscaped() && !farm && !(city.terrain.civicCrossroads() && civicBuilding)) {
            lightDistrictBuilding(city, footprint, anchor, size, rotation, mirror, isExchangeHall(lot.name()));
        }
        if (!city.terrain.connectedFrontages() && rotatedDoor != null) {
            connectDistrictDoor(city, x1, z1, top, rotatedDoor, front, entryX, entryZ, entryGround, lot.name());
        }
        Set<BlockPos> thresholdObstructions = authored == null && city.terrain.gateTown() && rotatedDoor != null
                ? city.templatePlacer.thresholdObstructions(id, size, rotation, mirror, rotatedDoor, front) : Set.of();
        if (authored != null) {
            if (civicBuilding) {
                // The gate-facing entrances go straight to their mirrored forecourt, not to
                // whichever secondary street happens to have the lowest terrain cost.
                int landing = city.terrain.finishedEarthworks()
                        ? TownLandform.civicForecourtReach(entry.x(), true) : CIVIC_COURT_REACH - 4;
                int forecourtZ = CROSS_MARKET_Z + front.getStepZ() * landing;
                int reach = Math.abs(forecourtZ - entry.z());
                int targetLevel = 2 * (marketSquareFloor(city.terrain) - city.floor.getY() + 1);
                for (int step = 0; step < reach; step++) {
                    int z = entry.z() + front.getStepZ() * step;
                    int level = TownRoadGrades.halfStepAt(entryLevel, targetLevel, step, reach);
                    for (int side = -1; side <= 1; side++) {
                        int x = entry.x() + side;
                        if (!city.pavedGrounds.containsKey(ChunkPos.pack(x, z))) {
                            city.paveHalfStep(x, z, level, Blocks.POLISHED_ANDESITE.defaultBlockState());
                            city.streetWidths.put(ChunkPos.pack(x, z), 3);
                            city.connectedPavement.add(ChunkPos.pack(x, z));
                        }
                    }
                }
            } else if (connection != null) city.commitFrontage(connection, halfWidth);
            joinAuthoredEntrance(city, entry, front, x1 + rotatedDoor.getX(), z1 + rotatedDoor.getZ(), entryLevel, authored);
        } else if (civicBuilding) {
            Direction across = front.getClockWise();
            for (int offset = -halfWidth; offset <= halfWidth; offset++) {
                int x = entry.x() + offset * across.getStepX();
                int z = entry.z() + offset * across.getStepZ();
                city.paveHalfStep(x, z, 2 * (entry.y() + 1), Blocks.STONE_BRICKS.defaultBlockState());
                city.connectedPavement.add(ChunkPos.pack(x, z));
            }
            paveDistrictThreshold(city, entry, front, x1 + rotatedDoor.getX(), z1 + rotatedDoor.getZ(), lot.name(), thresholdObstructions, building);
        } else if (connection != null) {
            city.commitFrontage(connection, halfWidth);
            if (city.terrain.civicLayout()) {
                paveDistrictThreshold(city, entry, front, x1 + rotatedDoor.getX(), z1 + rotatedDoor.getZ(), lot.name(), thresholdObstructions, building);
            } else if (city.terrain.furnishedFrontages()) city.finishEntranceLanding(entry, front);
        }
        if (city.terrain.furnishedFrontages()) furnishTownInterior(city, lot.name(), anchor, size, rotation);
        if (isExchangeHall(lot.name())) {
            if (!city.landscaped()) {
                city.setter.sign(city.floor.offset(entryX + 3, top + 1, entryZ),
                        new String[]{lot.name().equals("guild_hall") ? "910 交易与镇务大厅" : "910 交易大厅", "阿玖在大厅内", "南侧是菜市场"});
            }
            if (!city.terrain.furnishedFrontages()) {
                city.setAtLevel(entryX - 2, entryGround + 1, entryZ, ModBlocks.TOWN_NOTICE_BOARD.get().defaultBlockState());
            }
            if (lot.name().equals("guild_hall")) {
                city.setAtLevel(x1 + 16, top + 3, z1 + 70, ModBlocks.TOWN_NOTICE_BOARD.get().defaultBlockState());
                city.setter.sign(anchor.offset(22, 3, 70), new String[]{"910 镇务办", "查看委托与公告", "阿玖负责交易"});
                if (city.landscaped()) city.setter.npcPost("guildmaster", anchor.offset(20, 3, 70));
            }
        }
        city.frontages.add(entry);
        if (city.terrain.finishedRoads() && door != null) city.doorFrontages.add(entry);
        if (city.terrain.civicLayout() && lot.name().equals("cattle_barn")) {
            for (int i = 0; i < 6; i++) {
                BlockPos stall = new BlockPos(46 + i * 2, 1, 28 + i % 2 * 2);
                city.setter.npcPost("barn_cow:" + i, anchor.offset(districtLocal(stall, size, rotation)));
            }
        }
        if (city.landscaped() && (civicBuilding || isExchangeHall(lot.name()) || switch (lot.name()) {
            case "warehouse_forge", "bandel_tavern", "medieval_grand_warehouse", "medieval_bakery",
                    "stone_brick_clocktower", "tea_house", "grand_medieval_tavern", "grand_guild_warehouse",
                    "crying_creeper_temple", "sculk_temple", "airship_station_tower", "leviathan_lighthouse",
                    "farm_windmill_1", "farm_windmill_2", "farm_windmill_3" -> true;
            default -> false;
        })) city.guardFrontages.add(entry);
        if (farm && !city.terrain.connectedFrontages()) {
            if (city.terrain.finishedRoads() && door != null) city.connectDoorFrontage(entry, 96);
            else city.connectToRoad(entry.x(), entry.z(), 52, entry.y());
        }
        if (lot.name().equals("medieval_bridge")) {
            city.frontages.add(new Frontage(cx, z1 - 2, top));
        }
        if (farm) {
            if (city.terrain.ruralSettlements() && lot.role() != null && lot.role().startsWith("rural_")) {
                placeRuralFrontageSign(city, lot, entry, front);
            }
            if (city.terrain.connectedFrontages()) {
                Direction across = front.getClockWise();
                for (int stride : new int[]{2, -2, 3, -3}) {
                    int lampX = entryX + stride * across.getStepX(), lampZ = entryZ + stride * across.getStepZ();
                    if (!city.canDecorateGap(lampX, lampZ)) continue;
                    city.earthwork(lampX, lampZ, entryGround, 3, Blocks.STONE_BRICKS.defaultBlockState());
                    placeLowStreetLantern(city, lampX, lampZ, entryGround);
                    city.reserve(lampX, lampX, lampZ, lampZ);
                    break;
                }
            } else placeFarmLantern(city, entryX, entryGround, entryZ, front.getClockWise());
        } else if (city.terrain.civicCrossroads() && civicBuilding) {
            // Matched signs and lanterns are part of the precinct rather than random lot furniture.
        } else if (city.landscaped()) {
            placeDistrictMarker(city, entry, front, lot.name());
        } else {
            placeDistrictBanner(city, entryX, entryGround, entryZ, front);
        }
        if (city.terrain.repairLayout() && rotatedDoor != null && !lot.name().equals("medieval_bridge")
                && !(city.terrain.civicCrossroads() && civicBuilding)) {
            Direction across = front.getClockWise();
            BlockPos doorFoot = new BlockPos(x1 + rotatedDoor.getX(), entryGround, z1 + rotatedDoor.getZ());
            for (int offset : new int[]{halfWidth + 2, -halfWidth - 2, halfWidth + 3, -halfWidth - 3}) {
                BlockPos flag = doorFoot.relative(front, 2).relative(across, offset);
                if (placeBuildingFlag(city, flag, front)) break;
            }
        }
        if (city.landscaped() && lot.name().equals("bandel_tavern")) {
            furnishTavern(city, anchor, size, rotation);
        }
        if (city.terrain.workingNeighborhoods() && lot.role() != null && TownHouseholdPlan.isAddress(lot.role())) {
            city.templatePlacer.householdBeds(id, anchor, size, rotation, mirror, city.setter, lot.role(),
                    city.floor.offset(entryX, entryGround + 1, entryZ));
        }
        if (lot.role() != null) {
            BlockPos station = city.landscaped() ? districtNpcStation(lot.name()) : null;
            if (station != null && city.terrain.chapterTwoLayout() && lot.name().equals("warehouse_forge")) {
                station = station.below();
            }
            BlockPos post = station != null ? anchor.offset(districtLocal(station, size, rotation, mirror))
                    : lot.npcY() >= 0 ? anchor.offset(lot.npcX(), lot.npcY(), lot.npcZ())
                    : city.floor.offset(entryX, entryGround + 1, entryZ);
            city.setter.npcPost(lot.role(), post);
            if (city.terrain.chapterTwoLayout()) {
                city.chapterPosts.add(lot.role());
                furnishChapterStation(city, lot.role(), anchor, size, rotation, entry, front);
            }
            if (city.landscaped() && lot.role().startsWith("home:")) {
                int family = Integer.parseInt(lot.role().substring("home:".length()));
                Direction across = front.getClockWise();
                for (int member = 0; member < TownHouseholds.size(family); member++) {
                    int lateral = (member % 3 - 1) * 3;
                    int forward = member / 3 * 3;
                    BlockPos spot = post.relative(across, lateral).relative(front, forward);
                    city.setter.npcPost(lot.role() + ":" + member, spot);
                }
            }
        }
        if (city.terrain.workingNeighborhoods()) {
            boolean airship = lot.name().equals("airship_station_tower");
            if (airship) city.setter.npcPost("airship", city.floor.offset(entryX, entryGround + 1, entryZ));
            String role = airship ? "airship" : lot.role();
            if (civicBuilding || airship || isCoreRole(role) || "guildmaster".equals(role)
                    || "exchange_annex".equals(role)) {
                var path = new ArrayList<BlockPos>();
                if (connection != null) {
                    for (var step : connection.steps()) {
                        var cell = step.cell();
                        var paved = city.pavedPost(cell.x(), cell.z(), 0);
                        if (paved != null && !path.contains(paved)) path.add(paved);
                    }
                }
                if (path.size() < 3) {
                    // The mirrored civic wings use their authored apron, not a normal parcel connector.
                    path.clear();
                    Direction along = front.getClockWise();
                    for (int outward = 2; outward <= 8 && path.size() < 3; outward++) {
                        path.clear();
                        for (int d = -2; d <= 2; d++) {
                            int x = entryX + outward * front.getStepX() + d * along.getStepX();
                            int z = entryZ + outward * front.getStepZ() + d * along.getStepZ();
                            var paved = city.pavedPost(x, z, 0);
                            if (paved == null || !city.connectedPavement.contains(ChunkPos.pack(x, z))) path.clear();
                            else path.add(paved);
                        }
                    }
                }
                // Keep existing role IDs where possible so upgrading a save doesn't duplicate its squads.
                String routeKey = !civicBuilding && role != null ? role : lot.name() + "_" + cx + "_" + cz;
                addPatrolCircuit(city, "building_" + routeKey, path);
            }
        }
        return true;
    }

    private static int districtStreetHalfWidth(Builder city, DistrictLot lot) {
        if (lot.role() != null && lot.role().startsWith("home:")) return residentialStreetHalfWidth(city);
        return switch (lot.name()) {
            case "cherry_farmhouse", "strawberry_cottage", "jungle_pavilion", "earth_tree_statue", "cherry_pond",
                    "sakura_cottage", "medieval_field_cottage", "medieval_residential", "hearth_cottage",
                    "barrel_cabin", "farm_cottage_1", "farm_cottage_2", "azure_cherry_manor", "azure_house"
                    -> residentialStreetHalfWidth(city);
            default -> serviceStreetHalfWidth(city);
        };
    }

    private static int buriedTerrainLayers(String name) {
        return switch (name) {
            case "cherry_pond" -> 3;
            case "crying_creeper_temple", "azure_cherry_manor", "grand_medieval_tavern", "stone_brick_clocktower",
                 "medieval_residential", "medieval_field_cottage" -> 1;
            default -> 0;
        };
    }

    private static List<int[]> districtLotShifts(DistrictLot lot) {
        List<int[]> shifts = new ArrayList<>();
        shifts.add(new int[]{0, 0});
        if (isExchangeHall(lot.name()) || lot.name().equals("medieval_bridge")) {
            return shifts;
        }
        for (int radius : new int[]{8, 16, 24, 32, 44}) {
            for (int x : new int[]{-radius, 0, radius}) {
                for (int z : new int[]{-radius, 0, radius}) {
                    if (x != 0 || z != 0) shifts.add(new int[]{x, z});
                }
            }
        }
        return shifts;
    }

    private static BlockPos finishedDistrictDoor(String name) {
        return switch (name) {
            // Windmills 1 and 3 use open portals rather than door blocks.
            case "farm_windmill_1" -> new BlockPos(15, 2, 22);
            case "farm_windmill_3" -> new BlockPos(11, 1, 7);
            case "grand_medieval_tavern" -> new BlockPos(7, 1, 42);
            case "hearth_cottage" -> new BlockPos(12, 4, 20);
            case "crying_creeper_temple" -> new BlockPos(25, 4, 13);
            case "sculk_temple" -> new BlockPos(15, 6, 24);
            case "leviathan_lighthouse" -> new BlockPos(26, 2, 27);
            case "airship_station_tower" -> new BlockPos(12, 1, 20);
            default -> districtDoor(name);
        };
    }

    private static BlockPos districtDoor(String name) {
        return switch (name) {
            case "trading_hall", "guild_hall" -> new BlockPos(19, 3, 71);
            case "farm_windmill" -> new BlockPos(14, 1, 16);
            case "farm_windmill_2" -> new BlockPos(5, 1, 3);
            case "farm_cottage_1" -> new BlockPos(17, 1, 12);
            case "farm_cottage_2" -> new BlockPos(9, 1, 23);
            case "bandel_tavern" -> new BlockPos(8, 1, 3);
            case "warehouse_forge" -> new BlockPos(16, 1, 17);
            case "medieval_grand_warehouse" -> new BlockPos(22, 1, 21);
            case "stone_brick_clocktower" -> new BlockPos(14, 1, 24);
            case "medieval_bakery" -> new BlockPos(5, 1, 9);
            case "medieval_residential" -> new BlockPos(13, 4, 14);
            case "barrel_cabin" -> new BlockPos(5, 2, 5);
            case "medieval_field_cottage" -> new BlockPos(17, 1, 9);
            case "sakura_cottage" -> new BlockPos(22, 5, 16);
            case "tea_house" -> new BlockPos(22, 1, 30);
            default -> null;
        };
    }

    private static BlockPos districtNpcStation(String name) {
        return switch (name) {
            case "town_hall" -> new BlockPos(11, 3, 14);
            case "civic_exchange" -> new BlockPos(27, 1, 11);
            case "bandel_tavern" -> new BlockPos(15, 1, 7);
            case "warehouse_forge" -> new BlockPos(16, 2, 15);
            case "medieval_grand_warehouse" -> new BlockPos(24, 1, 18);
            case "stone_brick_clocktower" -> new BlockPos(14, 3, 16);
            case "tea_house" -> new BlockPos(21, 1, 25);
            case "medieval_bakery" -> new BlockPos(5, 1, 13);
            default -> null;
        };
    }

    /** Small set pieces beside, never on, the counter-to-work walking line. */
    private static void furnishChapterStation(Builder city, String role, BlockPos anchor, Vec3i size,
                                               Rotation rotation, Frontage entry, Direction front) {
        BlockPos work;
        BlockPos rest;
        switch (role) {
            case "vendor" -> {
                fixture(city, anchor, size, rotation, 14, 3, 13, Blocks.BOOKSHELF, true);
                fixture(city, anchor, size, rotation, 14, 3, 15, Blocks.LECTERN, false);
                work = new BlockPos(14, 3, 14);
                rest = new BlockPos(9, 3, 14);
            }
            case "innkeeper" -> {
                // A warm-food shelf next to the runner's corner and a space to check the delivery book.
                fixture(city, anchor, size, rotation, 10, 1, 7, Blocks.SMOKER, false);
                fixture(city, anchor, size, rotation, 12, 1, 7, Blocks.BARREL, true);
                fixture(city, anchor, size, rotation, 11, 1, 8, Blocks.LECTERN, false);
                fixture(city, anchor, size, rotation, 18, 1, 9, Blocks.POTTED_FERN, false);
                work = new BlockPos(11, 1, 7);
                rest = new BlockPos(17, 1, 8);
            }
            case "blacksmith" -> {
                fixture(city, anchor, size, rotation, 15, 1, 13, Blocks.BARREL, true);
                fixture(city, anchor, size, rotation, 17, 1, 13, Blocks.ANVIL, false);
                work = new BlockPos(16, 1, 13);
                rest = new BlockPos(16, 1, 16);
            }
            case "baker" -> {
                fixture(city, anchor, size, rotation, 4, 1, 12, Blocks.COMPOSTER, false);
                fixture(city, anchor, size, rotation, 4, 1, 14, Blocks.BARREL, true);
                work = new BlockPos(5, 1, 12);
                rest = new BlockPos(5, 1, 14);
            }
            case "quartermaster" -> {
                fixture(city, anchor, size, rotation, 27, 1, 16, Blocks.LECTERN, false);
                fixture(city, anchor, size, rotation, 27, 1, 18, Blocks.BARREL, true);
                work = new BlockPos(27, 1, 17);
                rest = new BlockPos(24, 1, 19);
            }
            case "gardener", "captain" -> {
                // Their default post is already on the frontage, so don't bring them into an unverified template.
                Direction side = front.getClockWise();
                for (int offset : new int[]{4, -4}) {
                    int x = entry.x() + side.getStepX() * offset, z = entry.z() + side.getStepZ() * offset;
                    if (!city.canDecorateGap(x, z) || city.waterDepth(x, z) != 0
                            || Math.abs(city.groundAt(x, z) - entry.y()) > 2) continue;
                    for (int i = 1; i <= 4; i++) {
                        int px = entry.x() + side.getStepX() * i * Integer.signum(offset);
                        int pz = entry.z() + side.getStepZ() * i * Integer.signum(offset);
                        if (city.canDecorateGap(px, pz)) city.earthwork(px, pz, entry.y(), 3, Blocks.POLISHED_ANDESITE.defaultBlockState());
                    }
                    city.reserve(x, x, z, z);
                    city.setAtLevel(x, entry.y() + 1, z, (role.equals("gardener") ? Blocks.COMPOSTER : Blocks.LECTERN).defaultBlockState());
                    city.setter.npcPost("routine:" + role + ":work", city.floor.offset(x - side.getStepX() * Integer.signum(offset),
                            entry.y() + 1, z - side.getStepZ() * Integer.signum(offset)));
                    return;
                }
                return;
            }
            default -> { return; }
        }
        city.setter.npcPost("routine:" + role + ":work", anchor.offset(districtLocal(work, size, rotation)));
        city.setter.npcPost("routine:" + role + ":rest", anchor.offset(districtLocal(rest, size, rotation)));
    }

    /** Blueprint-local fixtures audited against the authored floor and two blocks of clearance. */
    private static void furnishTownInterior(Builder city, String name, BlockPos anchor, Vec3i size, Rotation rotation) {
        switch (name) {
            case "guild_hall" -> {
                fixture(city, anchor, size, rotation, 17, 3, 70, Blocks.BARREL, true);
                fixture(city, anchor, size, rotation, 21, 3, 70, Blocks.BOOKSHELF, true);
            }
            case "bandel_tavern" -> {
                fixture(city, anchor, size, rotation, 10, 1, 5, Blocks.DARK_OAK_FENCE, false);
                fixture(city, anchor, size, rotation, 10, 2, 5, Blocks.SPRUCE_PRESSURE_PLATE, false);
                fixture(city, anchor, size, rotation, 11, 1, 5, Blocks.SPRUCE_STAIRS, false);
                fixture(city, anchor, size, rotation, 16, 1, 5, Blocks.BARREL, true);
            }
            case "warehouse_forge" -> {
                int y = city.terrain.chapterTwoLayout() ? 1 : 2;
                if (city.terrain.chapterTwoLayout()) {
                    // Lift only the middle strip of rug. The service post and its two routine stops
                    // must be on the spruce floor, not in the unsupported block above the carpet.
                    for (int z = 13; z <= 16; z++) {
                        city.setter.set(anchor.offset(districtLocal(new BlockPos(16, y, z), size, rotation)),
                                Blocks.AIR.defaultBlockState());
                    }
                }
                fixture(city, anchor, size, rotation, 15, y, 15, Blocks.BLAST_FURNACE, false);
                fixture(city, anchor, size, rotation, 17, y, 15, Blocks.SMITHING_TABLE, true);
            }
            case "medieval_grand_warehouse" -> {
                fixture(city, anchor, size, rotation, 7, 1, 11, Blocks.BARREL, true);
                fixture(city, anchor, size, rotation, 23, 1, 18, Blocks.BARREL, false);
                fixture(city, anchor, size, rotation, 25, 1, 17, Blocks.CRAFTING_TABLE, false);
            }
            case "medieval_bakery" -> {
                fixture(city, anchor, size, rotation, 4, 1, 13, Blocks.BARREL, true);
                fixture(city, anchor, size, rotation, 6, 1, 14, Blocks.SMOKER, false);
            }
            case "fisher_cottage" -> {
                fixture(city, anchor, size, rotation, 7, 5, 25, Blocks.BARREL, true);
                fixture(city, anchor, size, rotation, 9, 5, 23, Blocks.SMOKER, false);
            }
            default -> { }
        }
    }

    private static void fixture(Builder city, BlockPos anchor, Vec3i size, Rotation rotation,
                                int x, int y, int z, Block block, boolean lamp) {
        BlockPos position = anchor.offset(districtLocal(new BlockPos(x, y, z), size, rotation));
        BlockState state = block.defaultBlockState();
        Direction face = rotation.rotate(Direction.WEST);
        if (state.hasProperty(HorizontalDirectionalBlock.FACING)) {
            state = state.setValue(HorizontalDirectionalBlock.FACING, face);
        }
        city.setter.set(position, state);
        if (lamp) city.setter.set(position.above(), Blocks.LANTERN.defaultBlockState());
    }

    private static void furnishTavern(Builder city, BlockPos anchor, Vec3i size, Rotation rotation) {
        for (int x = 14; x <= 16; x++) {
            BlockPos counter = anchor.offset(districtLocal(new BlockPos(x, 1, 6), size, rotation));
            city.setter.set(counter, Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        }
        city.setter.set(anchor.offset(districtLocal(new BlockPos(17, 1, 7), size, rotation)), Blocks.BARREL.defaultBlockState());
        city.setter.set(anchor.offset(districtLocal(new BlockPos(6, 1, 8), size, rotation)), Blocks.OAK_FENCE.defaultBlockState());
        city.setter.set(anchor.offset(districtLocal(new BlockPos(6, 2, 8), size, rotation)),
                Blocks.SPRUCE_PRESSURE_PLATE.defaultBlockState());
        city.setter.npcPost("tavern_guest:0", anchor.offset(districtLocal(new BlockPos(5, 1, 8), size, rotation)));
        city.setter.npcPost("tavern_guest:1", anchor.offset(districtLocal(new BlockPos(7, 1, 8), size, rotation)));
        city.setter.npcPost("tavern_guest:2", anchor.offset(districtLocal(new BlockPos(11, 1, 7), size, rotation)));
    }

    /** The entrance, footings, desks and template share the same horizontal transform. */
    private static void planExchangeWorkers(Builder city, BlockPos anchor, Vec3i size, Rotation rotation,
                                            Mirror mirror, String side) {
        for (int row : new int[]{10, 14}) {
            for (int x = 24; x <= 38; x += 2) {
                addExchangeBooth(city, anchor, size, rotation, mirror, side, x, row,
                        x, row == 10 ? 9 : 15);
            }
        }
        for (int row = 24; row <= 44; row += 4) {
            addExchangeBooth(city, anchor, size, rotation, mirror, side, 10, row, 9, row);
            addExchangeBooth(city, anchor, size, rotation, mirror, side, 16, row, 17, row);
        }
    }

    private static void addExchangeBooth(Builder city, BlockPos anchor, Vec3i size, Rotation rotation,
                                         Mirror mirror, String side, int jobX, int jobZ, int standX, int standZ) {
        String booth = side + ":" + jobX + ":" + jobZ;
        city.setter.npcPost("exchange_worker:" + booth,
                anchor.offset(districtLocal(new BlockPos(standX, 1, standZ), size, rotation, mirror)));
        city.setter.npcPost("exchange_job:" + booth,
                anchor.offset(districtLocal(new BlockPos(jobX, 1, jobZ), size, rotation, mirror)));
    }

    private static BlockPos districtLocal(BlockPos pos, Vec3i size, Rotation rotation) {
        return districtLocal(pos, size, rotation, Mirror.NONE);
    }

    static BlockPos districtLocal(BlockPos pos, Vec3i size, Rotation rotation, Mirror mirror) {
        int x = mirror == Mirror.FRONT_BACK ? size.getX() - pos.getX() - 1 : pos.getX();
        int y = pos.getY();
        int z = mirror == Mirror.LEFT_RIGHT ? size.getZ() - pos.getZ() - 1 : pos.getZ();
        return switch (rotation) {
            case NONE -> mirror == Mirror.NONE ? pos : new BlockPos(x, y, z);
            case CLOCKWISE_90 -> new BlockPos(size.getZ() - z - 1, y, x);
            case CLOCKWISE_180 -> new BlockPos(size.getX() - x - 1, y, size.getZ() - z - 1);
            case COUNTERCLOCKWISE_90 -> new BlockPos(z, y, size.getX() - x - 1);
        };
    }

    private static void connectDistrictDoor(Builder city, int x1, int z1, int top, BlockPos door,
                                            Direction front, int entryX, int entryZ, int entryGround, String name) {
        int x = x1 + door.getX();
        int z = z1 + door.getZ();
        int steps = Math.abs(entryX - x) + Math.abs(entryZ - z);
        if (city.landscaped()) {
            Direction side = front.getClockWise();
            for (int step = 1; step <= steps; step++) {
                int width = isExchangeHall(name) && step >= 4 ? 3 : step >= steps - 1 ? 1 : 0;
                for (int offset = -width; offset <= width; offset++) {
                    int px = x + front.getStepX() * step + side.getStepX() * offset;
                    int pz = z + front.getStepZ() * step + side.getStepZ() * offset;
                    // Keep the template's threshold and limit clearing to walkable headroom.
                    long key = ChunkPos.pack(px, pz);
                    if (city.terrain.finishedRoads() && city.pavedGrounds.containsKey(key)) continue;
                    if (city.terrain.connectedFrontages() && offset != 0 && !city.canPaintRoad(px, px, pz, pz)) continue;
                    city.gradeSurface(px, pz, entryGround, 2, offset == 0
                            ? Blocks.POLISHED_ANDESITE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
                    if (city.terrain.finishedRoads() && step < steps) city.reserve(px, px, pz, pz);
                }
            }
            return;
        }
        int start = name.equals("trading_hall") ? 5 : 2;
        for (int step = start; step <= steps; step++) {
            int px = x + front.getStepX() * step;
            int pz = z + front.getStepZ() * step;
            int y = top + Math.max(0, door.getY() - 1 - step * Math.max(1, door.getY() - 1) / Math.max(1, steps));
            city.earthwork(px, pz, y, 3, Blocks.ANDESITE.defaultBlockState());
        }
    }

    private static void joinAuthoredEntrance(Builder city, Frontage entry, Direction outward,
                                              int doorX, int doorZ, int level, AuthoredEntrance authored) {
        int distance = Math.abs(entry.x() - doorX) + Math.abs(entry.z() - doorZ);
        Direction across = outward.getClockWise();
        for (int step = 1; step <= distance; step++) {
            for (int side = -1; side <= 1; side++) {
                int x = doorX + outward.getStepX() * step + across.getStepX() * side;
                int z = doorZ + outward.getStepZ() * step + across.getStepZ() * side;
                if (authored.columns().contains(new BlockPos(step, 0, side)) || step <= authored.length() && side == 0) {
                    city.reserve(x, x, z, z);
                    continue;
                }
                long key = ChunkPos.pack(x, z);
                if (city.pavedGrounds.containsKey(key)) continue;
                int y = TownRoadGrades.pavementY(level);
                // Only request the two walking blocks here. Unlike a public road this
                // landing can sit under an authored lintel or porch roof.
                city.fillAtLevel(x, Math.min(city.groundAt(x, z), y) - 2, z, x, y - 1, z,
                        Blocks.COBBLESTONE.defaultBlockState());
                city.setAtLevel(x, y, z, ((level & 1) == 0 ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICK_SLAB).defaultBlockState());
                city.protectWalkway(x, z, y, 2);
                city.markPaved(x, z, y);
                if ((level & 1) != 0) city.slabRoads.add(key);
                city.streetWidths.put(key, 3);
                city.connectedPavement.add(key);
            }
        }
    }

    private static void paveDistrictThreshold(Builder city, Frontage entry, Direction outward,
                                              int doorX, int doorZ, String name, Set<BlockPos> obstructions, BoundingBox building) {
        int steps = Math.abs(entry.x() - doorX) + Math.abs(entry.z() - doorZ);
        Direction across = outward.getClockWise();
        for (int step = 1; step <= steps; step++) {
            // The two exchanges already have a three-wide quartz stair against the doorway.
            if (city.terrain.gateTown() && name.equals("civic_exchange") && step == 1) continue;
            int width = city.terrain.gateTown() || step >= steps - 2 ? 1 : 0;
            if (name.equals("civic_exchange") && step == 1) width = 0;
            for (int offset = -width; offset <= width; offset++) {
                int x = doorX + outward.getStepX() * step + across.getStepX() * offset;
                int z = doorZ + outward.getStepZ() * step + across.getStepZ() * offset;
                if (city.terrain.gateTown() && offset != 0 && obstructions.contains(new BlockPos(step, 0, offset))) continue;
                Integer paved = city.pavedGrounds.get(ChunkPos.pack(x, z));
                boolean shoulder = city.terrain.gateTown() && offset != 0;
                if (shoulder && paved == null && (city.waterDepth(x, z) != 0
                        || !building.isInside(new BlockPos(x, 0, z)) && !city.canPaintRoad(x, x, z, z))) continue;
                if (paved != null) {
                    if (city.terrain.repairLayout()) city.protectWalkway(x, z, paved, shoulder ? 2 : 3);
                    continue;
                }
                int y = entry.y();
                if (!shoulder) {
                    city.setter.clearAbove(city.floor.getX() + x, city.floor.getY() + y + 1, city.floor.getZ() + z);
                }
                city.fillAtLevel(x, Math.min(city.groundAt(x, z), y) - 1, z, x, y - 1, z,
                        Blocks.STONE_BRICKS.defaultBlockState());
                city.setAtLevel(x, y, z, Blocks.POLISHED_ANDESITE.defaultBlockState());
                city.fillAtLevel(x, y + 1, z, x, y + 2, z, Blocks.AIR.defaultBlockState());
                if (city.terrain.repairLayout()) {
                    city.protectWalkway(x, z, y, shoulder || step == 1 ? 2 : 3);
                    city.markPaved(x, z, y);
                }
                city.reserve(x, x, z, z);
            }
        }
    }

    private static void placeDistrictMarker(Builder city, Frontage entry, Direction front, String building) {
        String[] lines = switch (building) {
            case "town_hall" -> city.terrain.townHallLayout()
                    ? new String[]{"市政厅", "镇长阿玖 · 接待", "镇务 · 行政内城"}
                    : new String[]{"910 市政厅", "行政内城 · 第一环", "镇务 · 公告 · 委托"};
            case "civic_exchange" -> city.terrain.townHallLayout()
                    ? new String[]{entry.x() < 0 ? "西交易所" : "东交易所", entry.x() < 0 ? "公会委托 · 唐砚" : "村民交易 · 市集", "行政内城 · 第一环"}
                    : new String[]{"910 中央菜市场", entry.x() < 0 ? "西交易所 · 阿玖" : "东交易所 · 市集", "行政内城 · 第一环"};
            case "cattle_barn" -> new String[]{"城南牛舍", "行政内城 · 第三环", "牧场与产业区"};
            case "earth_tree_statue" -> new String[]{"地球树广场", "中央广场 · 居民区"};
            case "cherry_park_tree" -> new String[]{"樱花公园", "中央广场 · 居民区"};
            case "trading_hall", "guild_hall" -> new String[]{"910 交易大厅", "阿玖 · 交易与接待", "市集在大厅南侧"};
            case "warehouse_forge" -> new String[]{"熔炉工坊", "铁匠 · 装备维护"};
            case "bandel_tavern", "grand_medieval_tavern" -> new String[]{"旅店", "休息与邻里消息"};
            case "medieval_grand_warehouse", "grand_guild_warehouse" -> new String[]{"物资仓库", "仓库总管 · 补给"};
            case "medieval_bakery" -> new String[]{"面包坊", "新鲜烘焙"};
            case "cherry_pond" -> new String[]{"樱池花园", "园丁 · 花种与花束"};
            case "stone_brick_clocktower" -> new String[]{"石砖钟楼", "整点报时 · 城镇地标"};
            case "tea_house" -> new String[]{"茶坊", "镇务管家 · 地点指引"};
            case "watchtower_cottage" -> new String[]{"城防值所", "卫兵队长 · 城防"};
            case "crying_creeper_temple", "sculk_temple" -> new String[]{"山丘遗迹", "沿石阶前往"};
            case "airship_station_tower" -> new String[]{"飞行驿站", "空港与航线"};
            case "leviathan_lighthouse" -> new String[]{"灯塔", "港湾导航"};
            default -> null;
        };
        if (lines == null) return;
        Direction across = front.getClockWise();
        BlockPos start = new BlockPos(entry.x(), entry.y(), entry.z());
        if (city.terrain.civicLayout()) {
            BlockPos markerLine = building.equals("town_hall") || building.equals("civic_exchange")
                    ? start.relative(front.getOpposite()) : start;
            for (int offset : new int[]{7, -7, 9, -9, 11, -11}) {
                if (placeNoticeKiosk(city, markerLine.relative(across, offset), front, lines)) return;
            }
            return;
        }
        for (int offset : new int[]{4, -4, 5, -5, 6, -6}) {
            BlockPos marker = start.relative(across, offset);
            BlockPos sign = marker.relative(front);
            if (!city.canReserve(marker.getX(), sign.getX(), marker.getZ(), sign.getZ())
                    || Math.abs(city.groundAt(marker.getX(), marker.getZ()) - marker.getY()) > 4
                    || city.waterDepth(marker.getX(), marker.getZ()) > 1) continue;
            city.reserve(marker.getX(), sign.getX(), marker.getZ(), sign.getZ());
            city.earthwork(marker.getX(), marker.getZ(), marker.getY(), 5, Blocks.STONE_BRICKS.defaultBlockState());
            placeServiceMarker(city, marker, front, lines);
            return;
        }
    }

    private static boolean placeNoticeKiosk(Builder city, BlockPos base, Direction front, String[] lines) {
        Direction across = front.getClockWise();
        for (int offset = -1; offset <= 1; offset++) {
            for (int depth = 0; depth <= (city.terrain.repairLayout() ? 2 : 1); depth++) {
                BlockPos foot = base.relative(across, offset).relative(front, depth);
                if (!city.canDecorateGap(foot.getX(), foot.getZ()) || city.waterDepth(foot.getX(), foot.getZ()) > 0
                        || Math.abs(city.groundAt(foot.getX(), foot.getZ()) - base.getY()) > 5) return false;
            }
        }
        if (city.terrain.adaptiveLayout()) buildCivicNotice(city, base, front, lines);
        else buildNoticeKiosk(city, base, front, lines);
        return true;
    }

    private static void buildCivicNotice(Builder city, BlockPos base, Direction front, String[] lines) {
        Direction across = front.getClockWise();
        for (int i = -1; i <= 1; i++) {
            BlockPos pillar = base.relative(across, i);
            for (int d = 0; d <= 2; d++) {
                BlockPos foot = pillar.relative(front, d);
                city.gradeSurface(foot.getX(), foot.getZ(), foot.getY(), 4,
                        (d == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.SMOOTH_STONE).defaultBlockState());
                city.reserve(foot.getX(), foot.getX(), foot.getZ(), foot.getZ());
            }
            setRelative(city, pillar.above(), i == 0 ? ModBlocks.TOWN_NOTICE_BOARD.get().defaultBlockState()
                    : Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            setRelative(city, pillar.above(2), Blocks.DEEPSLATE_TILES.defaultBlockState());
            setRelative(city, pillar.above(3), Blocks.DEEPSLATE_TILES.defaultBlockState());
            setRelative(city, pillar.above(4), Blocks.CUT_SANDSTONE_SLAB.defaultBlockState());
            if (i != 0) setRelative(city, pillar.relative(front).above(), Blocks.LANTERN.defaultBlockState());
        }
        var rect = new TownEmblemTile.Rectangle(base.above(3).relative(TownEmblemTile.right(front).getOpposite()), front, 3, 2);
        for (int row = 0; row < 2; row++) for (int col = 0; col < 3; col++) {
            city.setter.emblem(city.floor.offset(rect.target(col, row)), ModBlocks.TOWN_EMBLEM.get().face(front, true),
                    new TownEmblemTile(3, 2, col, row));
        }
        city.setter.sign(city.floor.offset(base.relative(front).above()),
                Blocks.DARK_OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, front), lines, true);
    }

    private static void buildNoticeKiosk(Builder city, BlockPos base, Direction front, String[] lines) {
        Direction across = front.getClockWise();
        for (int offset = -1; offset <= 1; offset++) {
            BlockPos foot = base.relative(across, offset);
            List<BlockPos> apron = city.terrain.repairLayout() ? List.of(foot, foot.relative(front), foot.relative(front, 2))
                    : List.of(foot, foot.relative(front));
            for (BlockPos point : apron) {
                city.gradeSurface(point.getX(), point.getZ(), point.getY(), 4, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                city.reserve(point.getX(), point.getX(), point.getZ(), point.getZ());
            }
            setRelative(city, foot.above(), offset == 0 ? ModBlocks.TOWN_NOTICE_BOARD.get().defaultBlockState()
                    : Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            setRelative(city, foot.above(2), city.terrain.townHallLayout()
                    ? ModBlocks.TOWN_NOTICE_BOARD.get().header(front, 2 - offset)
                    : (offset == 0 ? Blocks.DYED_TERRACOTTA.blue() : Blocks.STRIPPED_DARK_OAK_LOG).defaultBlockState());
            setRelative(city, foot.above(3), Blocks.DEEPSLATE_TILES.defaultBlockState());
            setRelative(city, foot.above(4), Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
            if (city.terrain.repairLayout()) {
                if (offset != 0) setRelative(city, foot.relative(front).above(), Blocks.LANTERN.defaultBlockState());
                if (offset == 1) setRelative(city, foot.above(5), bannerFacing(front));
                // No overhanging lanterns / blocks in front of the artwork.
                continue;
            }
            if (offset != 0) setRelative(city, foot.relative(front).above(3), Blocks.LANTERN.defaultBlockState()
                    .setValue(LanternBlock.HANGING, true));
            if (offset != 0) setRelative(city, foot.relative(front).above(4), Blocks.DEEPSLATE_TILES.defaultBlockState());
            if (offset == 1 && city.terrain.townHallLayout()) {
                setRelative(city, foot.relative(front).above(5), bannerFacing(front));
            }
        }
        int signHeight = city.terrain.townHallLayout() ? 1 : 2;
        city.setter.sign(city.floor.offset(base.above(signHeight).relative(front)),
                Blocks.DARK_OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, front), lines, true);
    }

    private static void placeServiceMarker(Builder city, BlockPos base, Direction front, String[] lines) {
        setRelative(city, base.above(), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        setRelative(city, base.above(2), Blocks.DYED_TERRACOTTA.blue().defaultBlockState());
        setRelative(city, base.above(3), Blocks.CUT_SANDSTONE.defaultBlockState());
        setRelative(city, base.above(4), Blocks.LANTERN.defaultBlockState());
        int signHeight = city.terrain.townHallLayout() ? 1 : 2;
        city.setter.sign(city.floor.offset(base.above(signHeight).relative(front)),
                Blocks.DARK_OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, front), lines, true);
    }

    private static boolean placeBuildingFlag(Builder city, BlockPos flag, Direction front) {
        int x = flag.getX(), z = flag.getZ();
        int ground = city.groundAt(x, z);
        if (!city.canDecorateGap(x, z) || city.waterDepth(x, z) > 0 || Math.abs(ground - flag.getY()) > 4) return false;
        city.reserve(x, x, z, z);
        city.gradeSurface(x, z, ground, 2, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        city.setAtLevel(x, ground + 1, z, Blocks.STONE_BRICKS.defaultBlockState());
        city.setAtLevel(x, ground + 2, z, bannerFacing(front));
        return true;
    }

    private static void placeDistrictBanner(Builder city, int x, int top, int z, Direction outward) {
        int dx = outward.getAxis() == Direction.Axis.Z ? 2 : 0;
        int dz = outward.getAxis() == Direction.Axis.X ? 2 : 0;
        city.earthwork(x + dx, z + dz, top, 4, Blocks.STONE_BRICKS.defaultBlockState());
        city.setAtLevel(x + dx, top + 1, z + dz, Blocks.SPRUCE_FENCE.defaultBlockState());
        city.setAtLevel(x + dx, top + 2, z + dz, bannerFacing(outward));
    }

    private static BlockState bannerFacing(Direction outward) {
        int rotation = switch (outward) {
            case WEST -> 4;
            case NORTH -> 8;
            case EAST -> 12;
            default -> 0;
        };
        return ModBlocks.MARKET_BANNER.get().defaultBlockState().setValue(BannerBlock.ROTATION, rotation);
    }

    private static void buildCompactCenter(Builder city, RandomSource random) {
        buildCompactExchange(city);
        buildMarketSquare(city);
        buildCompactLots(city, random);
    }

    static boolean isMarketSquareColumn(int x, int z) {
        return Math.abs(x) <= 32 && z >= 32 && z <= 77
                && Math.abs(x) + Math.max(0, 38 - z) * 2 + Math.max(0, z - 72) <= 33;
    }

    static boolean suitableCivicSite(HeightSampler surface, BlockPos site, int sea) {
        int floor = civicGrade(surface, site);
        // Include both exchanges, town hall, market forecourt and the first approaches.
        for (int x = -70; x <= 70; x += 10) {
            for (int z = -26; z <= 80; z += 8) {
                int y = surface.surfaceY(site.getX() + x, site.getZ() + z);
                if (y < sea || y - floor > 7 || floor - y > 7) return false;
            }
        }
        return true;
    }

    private static int civicGrade(HeightSampler surface, BlockPos site) {
        int[] heights = new int[14 * 11];
        int i = 0;
        for (int x = -65; x <= 65; x += 10) {
            for (int z = -20; z <= 80; z += 10) heights[i++] = surface.surfaceY(site.getX() + x, site.getZ() + z);
        }
        Arrays.sort(heights, 0, i);
        return heights[i / 2];
    }

    static int marketSquareFloor(MarketTownHeightGrid terrain) {
        if (terrain.contouredLayout()) return terrain.origin().getY();
        if (terrain.adaptiveLayout()) return civicGrade(terrain::surfaceY, terrain.origin());
        if (!terrain.gradedStreets()) return terrain.origin().getY() + sampledGround(terrain, -24, 24, 34, 74);
        BlockPos origin = terrain.origin();
        int[] heights = new int[45];
        int index = 0;
        for (int z = 32; z <= 80; z += 6) {
            for (int x = -24; x <= 24; x += 12) {
                heights[index++] = terrain.surfaceY(origin.getX() + x, origin.getZ() + z);
            }
        }
        Arrays.sort(heights);
        if (!terrain.landscaped()) return Math.min(heights[30] + 1, heights[22] + 3);
        int approach = terrain.surfaceY(origin.getX() - 3, origin.getZ() + 27);
        return Math.clamp(heights[22], approach - 4, approach + 3);
    }

    private static void buildMarketSquare(Builder city) {
        city.elevation = marketSquareFloor(city.terrain) - city.floor.getY();
        for (int x = -32; x <= 32; x++) {
            for (int z = 32; z <= (city.terrain.civicCrossroads() ? 78 : 77); z++) {
                if (!city.terrain.civicCrossroads() && !isMarketSquareColumn(x, z)) {
                    continue;
                }
                BlockState paving = city.terrain.civicCrossroads() ? crossMarketPaving(x, z)
                        : city.gradedStreets() ? city.terrain.repairLayout() && Math.abs(x) <= 4
                        ? formalStreetSurface(z, x, 4) : marketSquarePaving(x, z)
                        : Math.abs(x) <= 4 ? Blocks.POLISHED_ANDESITE.defaultBlockState() : marketPaving(x, z);
                city.earthwork(x, z, city.elevation, 4, paving);
                city.markPaved(x, z, city.elevation);
                if (city.terrain.connectedFrontages()) city.slabRoads.remove(ChunkPos.pack(x, z));
            }
        }
        if (city.terrain.civicCrossroads()) buildCivicCrossEntries(city);
        if (city.gradedStreets()) {
            buildMarketPavilions(city);
            return;
        }
        for (int i = 0; i < TOWN_STALLS.length; i++) {
            int[] stall = TOWN_STALLS[i];
            placeMarketTemplate(city, STALL_TEMPLATE_IDS.get(i % STALL_TEMPLATE_IDS.size()),
                    stall[0], stall[1], stall[0] < 0 ? Direction.EAST : Direction.WEST);
            if (i < STALL_WORKSTATIONS.length) {
                int side = Integer.signum(stall[0]);
                city.set(stall[0] + side * 2, 1, stall[1] + 2, STALL_WORKSTATIONS[i].defaultBlockState());
            }
        }
        for (int[] chest : TOWN_STOCK) {
            city.set(chest[0], 1, chest[1], ModBlocks.MARKET_STOCK_CHEST.get().defaultBlockState()
                    .setValue(HorizontalDirectionalBlock.FACING, chest[0] < 0 ? Direction.EAST : Direction.WEST));
        }
        city.set(-8, 1, 73, ModBlocks.TOWN_NOTICE_BOARD.get().defaultBlockState());
        for (int x : new int[]{-7, 7}) {
            city.set(x, 1, 74, Blocks.STONE_BRICKS.defaultBlockState());
            city.set(x, 2, 74, Blocks.SPRUCE_FENCE.defaultBlockState());
            city.set(x, 3, 74, city.expanded() ? bannerFacing(Direction.SOUTH)
                    : ModBlocks.MARKET_BANNER.get().defaultBlockState());
        }
        city.useGroundAt(-46, -34, 50, 60);
        if (city.buildableLot(-46, -34, 50, 60, city.elevation)) {
            city.pad(-46, -34, 50, 60, Blocks.COBBLESTONE.defaultBlockState());
            placeMarketTemplate(city, MARKET_FOUNTAIN, -40, 55, Direction.SOUTH);
        }
    }

    private static BlockState formalStreetSurface(int along, int across, int halfWidth) {
        int edge = Math.abs(across);
        if (edge == halfWidth) return Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        if (edge == halfWidth - 1 && halfWidth > 2) return Blocks.SMOOTH_STONE.defaultBlockState();
        if (halfWidth >= 4 && edge == 0 && Math.floorMod(along, 12) == 0) {
            return Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
        }
        return (halfWidth >= 4 ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS).defaultBlockState();
    }

    private static BlockState marketSquarePaving(int x, int z) {
        int across = Math.abs(x);
        if (across == 5 || across == 29 || (across > 5 && Math.floorMod(z - 37, 10) == 0)) {
            return Blocks.STONE_BRICKS.defaultBlockState();
        }
        if (across < 5) {
            return (Math.floorMod(z, 9) < 2 ? Blocks.SMOOTH_STONE : Blocks.POLISHED_ANDESITE).defaultBlockState();
        }
        return marketPaving(x, z);
    }

    private static boolean insideCivicCourt(int x, int z) {
        return Math.abs(x) <= CIVIC_COURT_EDGE + 5 && Math.abs(z - CROSS_MARKET_Z) <= CIVIC_COURT_REACH + 5;
    }

    private static BlockState crossMarketPaving(int x, int z) {
        int dz = Math.abs(z - CROSS_MARKET_Z);
        int dx = Math.abs(x);
        if (dx <= 4 || dz <= 4) return formalStreetSurface(Math.max(dx, dz), Math.min(dx, dz), 4);
        if (dz == 23 || dx == 32 || dz % 9 == 0) return Blocks.STONE_BRICKS.defaultBlockState();
        return (pathHash(dx, dz, 1635) < 36 ? Blocks.ANDESITE : Blocks.POLISHED_ANDESITE).defaultBlockState();
    }

    private static void buildCivicCrossEntries(Builder city) {
        // A single continuous surface joins the four-axis market, both gate-facing
        // forecourts, and the perimeter paths around the building wings.
        int level = 2 * (city.elevation + 1);
        boolean curved = city.terrain.finishedEarthworks();
        int edge = CIVIC_COURT_EDGE + 4 + (curved ? TownLandform.CIVIC_CURVE_DEPTH : 0);
        int courtReach = CIVIC_COURT_REACH + 4 + (curved ? TownLandform.CIVIC_CURVE_DEPTH : 0);
        for (int x = -edge; x <= edge; x++) {
            for (int dz = -courtReach; dz <= courtReach; dz++) {
                int dx = Math.abs(x), row = Math.abs(dz);
                int off = TownLandform.civicTrackOffset(x, dz, curved);
                if (off > 4 || dx <= 32 && row <= 23) continue;
                int z = CROSS_MARKET_Z + dz;
                city.paveHalfStep(x, z, level, formalStreetSurface(Math.max(dx, row), off, 4));
                city.streetWidths.put(ChunkPos.pack(x, z), 9);
            }
        }
        for (int side : new int[]{-1, 1}) for (int end : new int[]{-1, 1}) {
            for (int x : new int[]{19, 59, 77}) {
                int atX = side * x;
                int z = CROSS_MARKET_Z + end * (CIVIC_COURT_REACH + 5);
                if (!city.canDecorateGap(atX, z)) continue;
                city.earthwork(atX, z, city.elevation, 2, Blocks.STONE_BRICKS.defaultBlockState());
                placeLowStreetLantern(city, atX, z, city.elevation);
            }
        }
        for (Direction entrance : Direction.Plane.HORIZONTAL) {
            int reach = entrance.getAxis() == Direction.Axis.X ? 32 : 23;
            Direction across = entrance.getClockWise();
            var center = new BlockPos(0, city.elevation, CROSS_MARKET_Z).relative(entrance, reach);
            for (int side : new int[]{-1, 1}) {
                var post = center.relative(across, 6 * side);
                city.fillAtLevel(post.getX(), city.elevation + 1, post.getZ(), post.getX(), city.elevation + 5, post.getZ(),
                        Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
                setRelative(city, post.above(4).relative(across, -side), Blocks.LANTERN.defaultBlockState()
                        .setValue(LanternBlock.HANGING, true));
                city.reserve(post.getX(), post.getX(), post.getZ(), post.getZ());
            }
            for (int n = -6; n <= 6; n++) {
                var beam = center.relative(across, n).above(5);
                setRelative(city, beam, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState()
                        .setValue(RotatedPillarBlock.AXIS, across.getAxis()));
                for (int d = -1; d <= 1; d++) {
                    setRelative(city, beam.relative(entrance, d).above(), Blocks.DARK_OAK_SLAB.defaultBlockState());
                }
            }
        }
    }

    private static void buildMarketPavilions(Builder city) {
        DyeColor[] awnings = {DyeColor.RED, DyeColor.BLUE, DyeColor.GREEN, DyeColor.ORANGE};
        BlockState timber = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
        BlockState beam = timber.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        int stall = 0;
        for (int side : new int[]{-1, 1}) {
            for (int bay = 0; bay < MARKET_PAVILIONS.length; bay++) {
                boolean crossMarket = city.terrain.civicCrossroads();
                int pavilionRow = (crossMarket ? CROSS_MARKET_PAVILIONS : MARKET_PAVILIONS)[bay];
                int inward = crossMarket && pavilionRow > CROSS_MARKET_Z ? -1 : 1;
                int z = pavilionRow + (city.terrain.sixRings() ? city.layoutInt(350 + side * 8 + bay, 3) - 1 : 0);
                for (int pillar : MARKET_PILLARS) {
                    int x = side * (city.terrain.civicLayout() && pillar == 7 ? 8 : pillar);
                    for (int dz : new int[]{-3, 3}) {
                        city.set(x, 1, z + dz, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
                        city.fillAtLevel(x, city.elevation + 2, z + dz, x, city.elevation + 4, z + dz, timber);
                        city.set(x + (pillar < 28 ? side : -side), 3, z + dz,
                                Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                    }
                }
                for (int i = 6; i <= 29; i++) {
                    int x = side * i;
                    for (int dz = -3; dz <= 3; dz++) {
                        int rise = 3 - Math.abs(dz);
                        int pattern = Math.floorMod(i - 7, 7);
                        DyeColor cloth = pattern < 2 || rise == 3 ? DyeColor.WHITE
                                : awnings[crossMarket ? Math.min(bay, 3 - bay) : (bay + (side > 0 ? 2 : 0)) % awnings.length];
                        Block roof = i == 6 || i == 29 ? Blocks.SPRUCE_PLANKS : Blocks.WOOL.pick(cloth);
                        city.set(x, 5 + rise, z + dz, roof.defaultBlockState());
                    }
                    city.set(x, 4, z - 3, beam);
                    city.set(x, 4, z + 3, beam);
                }
                for (int across : PAVILION_STALLS) {
                    int x = side * across;
                    city.set(x + side, 1, z - inward, Blocks.BARREL.defaultBlockState());
                    int workstation = crossMarket ? Math.min(bay, 3 - bay) * 3 + (across - 11) / 7 : stall;
                    city.set(x, 1, z - 2 * inward, STALL_WORKSTATIONS[workstation % STALL_WORKSTATIONS.length].defaultBlockState());
                    for (int dx = -1; dx <= 1; dx++) {
                        city.set(x + dx, 1, z + inward, Blocks.SPRUCE_SLAB.defaultBlockState()
                                .setValue(SlabBlock.TYPE, SlabType.TOP));
                    }
                    city.set(x - side, 2, z + inward, switch (workstation % 4) {
                        case 0 -> Blocks.POTTED_RED_TULIP.defaultBlockState();
                        case 1 -> Blocks.CANDLE.defaultBlockState();
                        case 2 -> Blocks.FLOWER_POT.defaultBlockState();
                        default -> Blocks.FLOWER_POT.defaultBlockState();
                    });
                    city.setter.npcPost("stall:" + stall, city.floor.offset(x, city.elevation + 1, z));
                    stall++;
                }
                int visitor = side < 0 ? bay : bay + MARKET_PAVILIONS.length;
                city.setter.npcPost("market_visitor:" + visitor,
                        city.floor.offset(side * (bay % 2 == 0 ? 10 : 23), city.elevation + 1, z - (crossMarket ? 4 * inward : 5)));
                if (city.terrain.workingNeighborhoods()) city.setter.npcPost("market_counter:" + visitor,
                        city.floor.offset(side * PAVILION_STALLS[bay % PAVILION_STALLS.length], city.elevation + 1, z + 2 * inward));
            }
        }
        if (city.terrain.civicCrossroads()) {
            for (int side : new int[]{-1, 1}) {
                for (int z : new int[]{35, 48, 62, 75}) placeLowStreetLantern(city, 6 * side, z, city.elevation);
                for (int n : new int[]{-1, 1}) {
                    city.set(31 * side, 1, CROSS_MARKET_Z + 12 * n, ModBlocks.MARKET_STOCK_CHEST.get().defaultBlockState()
                            .setValue(HorizontalDirectionalBlock.FACING, side < 0 ? Direction.EAST : Direction.WEST));
                }
            }
            return;
        }
        int marketCurb = city.terrain.civicLayout() ? mainStreetHalfWidth(city) + 1 : 5;
        for (int x : new int[]{-marketCurb, marketCurb}) {
            for (int z : new int[]{47, 58, 68}) placeLowStreetLantern(city, x, z, city.elevation);
        }
        for (int x : new int[]{-31, 31}) {
            city.set(x, 1, 56, ModBlocks.MARKET_STOCK_CHEST.get().defaultBlockState()
                    .setValue(HorizontalDirectionalBlock.FACING, x < 0 ? Direction.EAST : Direction.WEST));
        }
        if (city.terrain.repairLayout()) {
            // Front of the market, facing arriving players. Leave the 9-wide
            // travel surface and the two rows where players read it unoccupied.
            var marker = new BlockPos(-7, city.elevation, 75);
            var lines = new String[]{"中央市集", "摊位 · 日常物资", "市政厅在北侧"};
            if (city.terrain.adaptiveLayout()) buildCivicNotice(city, marker, Direction.SOUTH, lines);
            else buildNoticeKiosk(city, marker, Direction.SOUTH, lines);
        } else if (city.terrain.civicLayout()) {
            buildNoticeKiosk(city, new BlockPos(-11, city.elevation, 75), Direction.SOUTH,
                    new String[]{"中央市集", "摊位 · 日常物资", "市政厅在北侧"});
        } else city.set(-7, 1, 76, ModBlocks.TOWN_NOTICE_BOARD.get().defaultBlockState());
        for (int x : new int[]{-marketCurb, marketCurb}) {
            for (int z : new int[]{36, 76}) {
                if (city.terrain.civicLayout() && (z == 36 || city.terrain.repairLayout() && x < 0)) continue;
                if (city.landscaped() && x == -marketCurb) {
                    placeServiceMarker(city, new BlockPos(x, city.elevation, z),
                            z < 40 ? Direction.NORTH : Direction.SOUTH,
                            new String[]{"910 中央市集", "摊位 · 日常物资", "公告牌在南口"});
                    continue;
                }
                city.set(x, 1, z, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
                city.set(x, 2, z, Blocks.SPRUCE_FENCE.defaultBlockState());
                city.set(x, 3, z, bannerFacing(z < 40 ? Direction.NORTH : Direction.SOUTH));
            }
        }
    }

    private static void buildCompactLots(Builder city, RandomSource random) {
        for (int i = 0; i < TOWN_CIVIC.length; i++) {
            int[] lot = TOWN_CIVIC[i];
            placeTemplateBuilding(city, CIVIC_TEMPLATE_IDS.get(i), lot[0], lot[1], streetFacing(lot), random, 24);
        }
        for (int i = 0; i < TOWN_HOMES.length; i++) {
            int[] lot = TOWN_HOMES[i];
            placeTemplateBuilding(city, HOUSE_TEMPLATE_IDS.get(i), lot[0], lot[1], streetFacing(lot), random, 24);
        }
        placeTemplateBuilding(city, templateId("imported/medieval_bakery"), -27, 88, Direction.EAST, random, 20);
        placeTemplateBuilding(city, templateId("imported/cherry_pond"), 27, 91, Direction.NORTH, random, 22);
        placeTemplateBuilding(city, templateId("imported/barrel_cabin"), -40, 4, Direction.EAST, random, 12);
        placeTemplateBuilding(city, templateId("imported/watchtower_cottage"), 72, -85, Direction.WEST, random, 32);
    }

    private static Direction streetFacing(int[] lot) {
        return lot[0] < 0 ? Direction.EAST : Direction.WEST;
    }

    private static void buildCompactExchange(Builder city) {
        int hallFloor = city.sampleGround(-12, 12, -19, 18);
        for (int x = -14; x <= 14; x++) {
            for (int z = -22; z <= 22; z++) {
                city.earthwork(x, z, hallFloor, 13, marketPaving(x, z));
            }
        }
        city.elevation = hallFloor;
        city.reserve(-14, 14, -22, 22);
        city.frontages.add(new Frontage(0, -23, hallFloor));
        city.frontages.add(new Frontage(0, 23, hallFloor));
        for (int z : new int[]{-19, 18}) {
            city.fill(-12, 12, 1, 2, z, z, Blocks.STONE_BRICKS.defaultBlockState());
            city.fill(-12, 12, 3, 8, z, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
            city.clear(-2, 2, 1, 5, z, z);
            city.fill(-3, -3, 1, 6, z, z, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
            city.fill(3, 3, 1, 6, z, z, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
            city.fill(-4, 4, 6, 6, z, z, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            for (int x : new int[]{-8, 8}) {
                city.fill(x - 2, x + 2, 4, 6, z, z, Blocks.GLASS.defaultBlockState());
                city.set(x, 3, z + (z < 0 ? -1 : 1), ModBlocks.MARKET_BANNER.get().defaultBlockState());
            }
        }
        for (int x : new int[]{-12, 12}) {
            city.fill(x, x, 1, 2, -19, 18, Blocks.STONE_BRICKS.defaultBlockState());
            city.fill(x, x, 3, 8, -19, 18, Blocks.SPRUCE_PLANKS.defaultBlockState());
            for (int z : new int[]{-16, -10, -5, 4, 10, 16}) {
                city.fill(x, x, 1, 9, z, z, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
                city.fill(x, x, 4, 6, z + 1, Math.min(z + 3, 17), Blocks.GLASS.defaultBlockState());
            }
            city.clear(x, x, 1, 4, -2, 1);
            city.frontages.add(new Frontage(x < 0 ? -15 : 15, 0, hallFloor));
        }
        for (int z = -20; z <= 19; z++) {
            for (int layer = 0; layer <= 6; layer++) {
                int x = 13 - 2 * layer;
                Block roof = z >= -4 && z <= 3 && layer >= 3 && layer <= 5
                        ? Blocks.GLASS : Blocks.DEEPSLATE_TILES;
                city.fill(x - 1, x, 9 + layer, 9 + layer, z, z, roof.defaultBlockState());
                city.fill(-x, 1 - x, 9 + layer, 9 + layer, z, z, roof.defaultBlockState());
                if (z == -19 || z == 18) {
                    city.fill(-x + 1, x - 1, 9 + layer, 9 + layer, z, z, Blocks.DARK_OAK_PLANKS.defaultBlockState());
                }
            }
        }
        city.fill(-1, 1, 15, 15, -20, 19, Blocks.DARK_PRISMARINE.defaultBlockState());
        for (int z : new int[]{-14, -7, 7, 14}) {
            for (int x : new int[]{-9, 9}) {
                city.fill(x, x, 1, 8, z, z, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                city.set(x + (x < 0 ? 1 : -1), 2, z, Blocks.LANTERN.defaultBlockState());
            }
        }
        city.fill(-5, -2, 1, 1, 10, 10, Blocks.SPRUCE_PLANKS.defaultBlockState());
        city.fill(2, 5, 1, 1, 10, 10, Blocks.SPRUCE_PLANKS.defaultBlockState());
        city.set(3, 2, 10, Blocks.LECTERN.defaultBlockState());
        city.fill(-10, -7, 1, 2, -17, -17, Blocks.BOOKSHELF.defaultBlockState());
        city.set(-7, 1, -16, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
        city.set(8, 1, -15, Blocks.BARREL.defaultBlockState());
        city.set(9, 1, -15, Blocks.CHEST.defaultBlockState());
        city.set(10, 1, -15, Blocks.BARREL.defaultBlockState());
        city.set(7, 1, 21, ModBlocks.TOWN_NOTICE_BOARD.get().defaultBlockState());
        city.setter.sign(city.floor.offset(-3, hallFloor + 1, 21), new String[]{"910 交易厅", "阿玖在厅内", "南门集市在身后"});
    }

    /** Keep the story cast present even when an imported landmark does not fit the terrain. */
    private static void buildChapterFallbackStations(Builder city) {
        record Station(String role, String title, String note, int x, int z, Block table, Block trim) {}
        var stations = List.of(
                new Station("captain", "城防值勤室", "夜巡图 · 城防队长", 37, -49, Blocks.CARTOGRAPHY_TABLE, Blocks.DARK_OAK_PLANKS),
                new Station("innkeeper", "西街小旅店", "送餐簿 · 玛拉", -65, -16, Blocks.SMOKER, Blocks.SPRUCE_PLANKS),
                new Station("blacksmith", "东街铁匠铺", "备料与维修 · 赫尔曼", 66, -15, Blocks.SMITHING_TABLE, Blocks.POLISHED_DEEPSLATE),
                new Station("baker", "西市面包坊", "早炉与送餐 · 艾拉", -54, 79, Blocks.SMOKER, Blocks.BRICKS),
                new Station("gardener", "东市小花圃", "花圃与暖灯 · 芙洛拉", 50, 82, Blocks.COMPOSTER, Blocks.CHERRY_PLANKS));
        for (Station station : stations) {
            if (city.chapterPosts.contains(station.role())) continue;
            chapterFrontage(city, station.x() + (city.terrain.sixRings() ? city.layoutInt(500 + station.x(), 71) - 35 : 0),
                    station.z() + (city.terrain.sixRings() ? city.layoutInt(760 + station.z(), 71) - 35 : 0), 3, 7, 125, false, (entry, inward) -> {
                var side = inward.getClockWise();
                int y = entry.getY() - city.floor.getY();
                BlockPos a = entry.relative(side, -3).subtract(city.floor);
                BlockPos b = entry.relative(side, 3).relative(inward, 7).subtract(city.floor);
                city.reserve(a.getX(), b.getX(), a.getZ(), b.getZ());
                for (int x = -3; x <= 3; x++) for (int row = 0; row <= 7; row++) {
                    BlockPos world = entry.relative(side, x).relative(inward, row);
                    BlockPos local = world.subtract(city.floor);
                    city.earthwork(local.getX(), local.getZ(), y, 5,
                            (Math.abs(x) >= 2 || row >= 2 ? Blocks.STONE_BRICKS : Blocks.POLISHED_ANDESITE).defaultBlockState());
                    if (row >= 2 && row <= 7) {
                        if (Math.abs(x) == 3 || row == 7 || row == 2 && Math.abs(x) >= 2) {
                            city.setter.set(world.above(), station.trim().defaultBlockState());
                            city.setter.set(world.above(2), (row == 2 || (row & 1) == 1 ? station.trim() : Blocks.GLASS_PANE).defaultBlockState());
                            city.setter.set(world.above(3), station.trim().defaultBlockState());
                        }
                        city.setter.set(world.above(4), Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
                    }
                }
                city.setter.sign(entry.relative(side, -2).relative(inward).above(),
                        new String[]{"910 菜市场", station.title(), station.note()});
                city.setter.set(entry.relative(side, 2).relative(inward, 5).above(), station.table().defaultBlockState());
                city.setter.set(entry.relative(side, -2).relative(inward, 6).above(), Blocks.BARREL.defaultBlockState());
                city.setter.set(entry.relative(side, -2).relative(inward, 6).above(2), Blocks.LANTERN.defaultBlockState());
                city.setter.set(entry.relative(side, 2).relative(inward, 3).above(), Blocks.POTTED_FERN.defaultBlockState());
                city.setter.set(entry.relative(side, -2).relative(inward, 3).above(), Blocks.DARK_OAK_STAIRS.defaultBlockState()
                        .setValue(StairBlock.FACING, side));
                city.setter.npcPost(station.role(), entry.relative(inward, 3).above());
                city.setter.npcPost("routine:" + station.role() + ":work", entry.relative(side).relative(inward, 5).above());
                city.setter.npcPost("routine:" + station.role() + ":rest", entry.relative(side.getOpposite()).relative(inward, 6).above());
                city.chapterPosts.add(station.role());
            });
        }
    }

    /** Reserve two publicly accessible lots before the housing infill consumes vacant frontage. */
    private static void buildChapterWorks(Builder city) {
        for (var project : TownChapterRules.Project.values()) {
            boolean west = project == TownChapterRules.Project.BRIDGE;
            int x = west ? -63 : 61, z = west ? 39 : 62;
            if (city.terrain.sixRings()) { x += city.layoutInt(815 + x, 49) - 24; z += city.layoutInt(990 + z, 61) - 30; }
            chapterFrontage(city, x, z, TownWorksPlot.HALF_WIDTH, TownWorksPlot.LENGTH,
                    140, true, (entry, inward) -> buildChapterPlot(city, new TownWorksPlot(project, entry, inward)));
        }
    }

    private static void chapterFrontage(Builder city, int preferredX, int preferredZ, int halfWidth, int length,
                                         int reach, boolean stayOnSide, java.util.function.BiConsumer<BlockPos, Direction> build) {
        for (int ring = 0; ring <= reach; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                int x = preferredX + dx;
                if (stayOnSide && x * Integer.signum(preferredX) < 22) continue;
                int dz = ring - Math.abs(dx);
                for (int sign : new int[]{1, -1}) {
                    int z = preferredZ + sign * dz;
                    for (Direction into : Direction.Plane.HORIZONTAL) {
                        BlockPos entry = chapterPlotEntry(city, x, z, into, halfWidth, length);
                        if (entry != null) {
                            build.accept(entry, into);
                            return;
                        }
                    }
                    if (dz == 0) break;
                }
            }
        }
    }

    private static BlockPos chapterPlotEntry(Builder city, int x, int z, Direction into, int halfWidth, int length) {
        Direction road = into.getOpposite(), side = into.getClockWise();
        int edgeX = x + road.getStepX(), edgeZ = z + road.getStepZ();
        long edge = ChunkPos.pack(edgeX, edgeZ);
        Integer floorY = city.pavedGrounds.get(edge);
        if (floorY == null || !city.connectedPavement.contains(edge) || city.waterDepth(edgeX, edgeZ) != 0) return null;
        for (int width : new int[]{-1, 1}) {
            long neighbor = ChunkPos.pack(edgeX + side.getStepX() * width, edgeZ + side.getStepZ() * width);
            if (!floorY.equals(city.pavedGrounds.get(neighbor)) || !city.connectedPavement.contains(neighbor)) return null;
        }
        BlockPos entry = city.floor.offset(x, floorY, z);
        BlockPos a = entry.relative(side, -halfWidth).subtract(city.floor);
        BlockPos b = entry.relative(side, halfWidth).relative(into, length).subtract(city.floor);
        if (!city.canReserve(a.getX(), b.getX(), a.getZ(), b.getZ())) return null;
        for (int px = Math.min(a.getX(), b.getX()); px <= Math.max(a.getX(), b.getX()); px++) {
            for (int pz = Math.min(a.getZ(), b.getZ()); pz <= Math.max(a.getZ(), b.getZ()); pz++) {
                if (!city.insideDistrict(px, pz, 18) || city.terrain.sixRings() && townRing(city.terrain, px, pz) != 1
                        || city.waterDepth(px, pz) > 0
                        || Math.abs(city.groundAt(px, pz) - floorY) > 4
                        || Math.abs(city.nativeGroundAt(px, pz) - floorY) > 10) return null;
            }
        }
        return entry;
    }

    private static void buildChapterPlot(Builder city, TownWorksPlot plot) {
        int half = TownWorksPlot.HALF_WIDTH;
        var a = plot.at(-half, 0, 0).subtract(city.floor);
        var b = plot.at(half, 0, TownWorksPlot.LENGTH).subtract(city.floor);
        city.reserve(a.getX(), b.getX(), a.getZ(), b.getZ());
        for (int x = -half; x <= half; x++) for (int z = 0; z <= TownWorksPlot.LENGTH; z++) {
            BlockPos local = plot.at(x, 0, z).subtract(city.floor);
            var paving = plot.paving(x, z);
            city.earthwork(local.getX(), local.getZ(), local.getY(), 4,
                    paving.isAir() ? Blocks.STONE_BRICKS.defaultBlockState() : paving);
        }
        for (var cell : plot.cells()) city.setter.set(cell.pos(), cell.open());
        boolean bridge = plot.project() == TownChapterRules.Project.BRIDGE;
        city.setter.sign(plot.at(-3, 1, 1), new String[]{"910 菜市场", bridge ? "西市木桥" : "东市晚归道",
                bridge ? "未通桥请走两侧" : "居民步道 · 暖灯", "现场工务请问" + (bridge ? "方栎" : "闻星")});
        city.setter.set(plot.at(3, 1, 2), (bridge ? Blocks.CRAFTING_TABLE : Blocks.SMITHING_TABLE).defaultBlockState());
        city.setter.set(plot.at(4, 1, 2), Blocks.BARREL.defaultBlockState());
        city.setter.set(plot.at(4, 2, 2), Blocks.LANTERN.defaultBlockState());
        for (int side : new int[]{-1, 1}) {
            city.setter.set(plot.at(side * 4, 1, 14), Blocks.SPRUCE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, plot.inward().getOpposite()));
            city.setter.set(plot.at(side * 5, 1, 12), Blocks.STONE_BRICKS.defaultBlockState());
            city.setter.set(plot.at(side * 5, 2, 12), Blocks.STONE_BRICK_WALL.defaultBlockState());
            city.setter.set(plot.at(side * 5, 3, 12), Blocks.LANTERN.defaultBlockState());
            city.setter.set(plot.at(side * 3, 1, 14), (bridge ? Blocks.POTTED_FERN : Blocks.POTTED_OXEYE_DAISY).defaultBlockState());
        }
        city.setter.set(plot.at(-4, 1, 3), Blocks.POTTED_FERN.defaultBlockState());
        for (int x : new int[]{3, 5}) for (int height = 1; height <= 3; height++) {
            city.setter.set(plot.at(x, height, 1), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
        }
        for (int x = 3; x <= 5; x++) for (int z = 1; z <= 3; z++) {
            city.setter.set(plot.at(x, 4, z), Blocks.SPRUCE_SLAB.defaultBlockState());
        }
        city.setter.npcPost(plot.key(), plot.entry());
        city.setter.npcPost(plot.project().speaker, plot.desk());
        var exit = plot.at(0, 0, TownWorksPlot.LENGTH + 1).subtract(city.floor);
        var rear = city.planFrontage(new Frontage(exit.getX(), exit.getZ(), exit.getY()), plot.inward(), 30,
                Math.min(a.getX(), b.getX()), Math.max(a.getX(), b.getX()),
                Math.min(a.getZ(), b.getZ()), Math.max(a.getZ(), b.getZ()), 1);
        if (rear != null) city.commitFrontage(rear, 1);
    }

    private static void buildTownAmenities(Builder city) {
        int[][] locations = {{-44, -8}, {43, -7}, {-43, 86}, {62, 84}};
        for (int i = 0; i < locations.length; i++) {
            int[] point = locations[i];
            int x = point[0];
            int z = point[1];
            if (!city.canReserve(x - 3, x + 3, z - 3, z + 3) || city.waterDepth(x, z) > 1) {
                continue;
            }
            city.useGroundAt(x - 2, x + 2, z - 2, z + 2);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    city.earthwork(x + dx, z + dz, city.elevation, 3,
                            (dx + dz) % 2 == 0 ? Blocks.COBBLESTONE.defaultBlockState()
                                    : Blocks.MOSSY_COBBLESTONE.defaultBlockState());
                }
            }
            if (i == 0) {
                city.set(x, 1, z, Blocks.CAMPFIRE.defaultBlockState());
                for (int side : new int[]{-1, 1}) {
                    city.set(x + side * 2, 1, z, Blocks.SPRUCE_STAIRS.defaultBlockState()
                            .setValue(StairBlock.FACING, side < 0 ? Direction.WEST : Direction.EAST));
                }
            } else if (i == 1) {
                city.set(x - 1, 1, z, Blocks.GRINDSTONE.defaultBlockState());
                city.set(x, 1, z, Blocks.SMITHING_TABLE.defaultBlockState());
                city.set(x + 1, 1, z, Blocks.WATER_CAULDRON.defaultBlockState());
            } else if (i == 2) {
                city.set(x - 1, 1, z, Blocks.SMOKER.defaultBlockState());
                city.set(x, 1, z, Blocks.BARREL.defaultBlockState());
                city.set(x + 1, 1, z, Blocks.CRAFTING_TABLE.defaultBlockState());
            } else {
                city.set(x, 1, z, Blocks.WATER_CAULDRON.defaultBlockState());
                city.set(x - 1, 1, z, Blocks.POTTED_POPPY.defaultBlockState());
                city.set(x + 1, 1, z, Blocks.POTTED_DANDELION.defaultBlockState());
            }
            city.reserve(x - 3, x + 3, z - 3, z + 3);
        }
        placeTownSign(city, -5, city.gate(true) + 13, "北门", "沿街往南走", "中央交易厅");
        placeTownSign(city, 7, 73, "南门集市", "沿街往北走", "交易厅与北门");
        placeTownSign(city, -43, -13, "西街旅店", "玛拉", "饭食与歇脚");
        placeTownSign(city, 48, -13, "东街铁匠铺", "赫尔曼", "装备整修");
    }

    private static void placeTownSign(Builder city, int x, int z, String... lines) {
        if (city.canDecorateGap(x, z) && city.waterDepth(x, z) <= 1) {
            city.setter.sign(city.floor.offset(x, city.groundAt(x, z) + 1, z), lines);
            city.reserve(x, x, z, z);
        }
    }

    private static void buildGradedMainStreets(Builder city) {
        int north = city.gate(true);
        int south = city.gate(false);
        int market = marketSquareFloor(city.terrain) - city.floor.getY();
        int junctionZ = city.terrain.sixRings() ? -86 + city.layoutInt(117, 23) : -71;
        int junctionY = city.sampleGround(-26, 26, junctionZ - 4, junctionZ + 4);
        junctionY = Math.clamp(junctionY, market - 32, market + 32);
        junctionY = Math.clamp(junctionY, city.gateGround(north) - 35, city.gateGround(north) + 35);
        for (int gate : new int[]{north, south}) {
            for (int z = gate - GATE_HALF_DEPTH; z <= gate + GATE_HALF_DEPTH; z++) {
                city.paveStreetRow(0, z, city.gateGround(gate), city.terrain.civicLayout() ? mainStreetHalfWidth(city) : city.landscaped() ? 5 : 3, false, null);
            }
            int direction = Integer.signum(gate);
            TownShoreLanding landing = city.approachLanding(gate);
            int approachZ = gate + direction * landing.distance();
            int approachY = city.groundAt(landing.x(), approachZ);
            if (city.terrain.finishedRoads() && city.waterDepth(landing.x(), approachZ) > 0) approachY++;
            int gateEdge = gate + direction * GATE_HALF_DEPTH;
            if (direction < 0) {
                city.paveStreet(approachZ, gateEdge, approachY, city.gateGround(gate),
                        z -> city.approachCenter(gate, z), true, !city.landscaped());
            } else {
                city.paveStreet(gateEdge, approachZ, city.gateGround(gate), approachY,
                        z -> city.approachCenter(gate, z), true, !city.landscaped());
            }
            if (direction < 0) {
                BlockPos terminal = city.pavedPost(landing.x(), approachZ, 0);
                if (terminal != null) city.setter.northTrailhead(terminal);
            }
        }
        int northStart = north + GATE_HALF_DEPTH;
        if (city.terrain.civicCrossroads()) {
            int northCourt = CROSS_MARKET_Z - CIVIC_COURT_REACH - 4;
            int southCourt = CROSS_MARKET_Z + CIVIC_COURT_REACH + 4;
            int southEnd = south - GATE_HALF_DEPTH;
            city.paveStreet(northStart, northCourt, city.gateGround(north), market,
                    z -> streetBend(z, northStart, northCourt, city.streetAmplitude(281)), false, false);
            city.paveStreet(southCourt, southEnd, market, city.gateGround(south),
                    z -> streetBend(z, southCourt, southEnd, city.streetAmplitude(283)), false, false);
            return;
        }
        city.paveStreet(northStart, junctionZ, city.gateGround(north), junctionY,
                z -> city.terrain.wide() ? streetBend(z, northStart, junctionZ, city.streetAmplitude(281)) : 0, false, !city.landscaped());
        int southEnd = south - GATE_HALF_DEPTH;
        city.paveStreet(MARKET_EDGE_SOUTH, southEnd, market, city.gateGround(south),
                z -> city.terrain.wide() && z >= 142 ? streetBend(z, 142, southEnd, city.streetAmplitude(283)) : 0,
                false, !city.landscaped());
        if (city.landscaped() && !city.terrain.adaptiveLayout()) buildCrossStreet(city);
        if (city.terrain.civicLayout()) {
            int plazaZ = 32;
            for (int z = junctionZ - mainStreetHalfWidth(city); z <= junctionZ + mainStreetHalfWidth(city); z++) {
                for (int x = -CIVIC_AVENUE_X - mainStreetHalfWidth(city); x <= CIVIC_AVENUE_X + mainStreetHalfWidth(city); x++) {
                    city.paveStreetCell(x, z, junctionY, false, null, false);
                }
            }
            for (int side : new int[]{-1, 1}) {
                city.paveStreet(junctionZ + mainStreetHalfWidth(city), plazaZ - mainStreetHalfWidth(city),
                        junctionY, market, row -> side * CIVIC_AVENUE_X + (city.terrain.sixRings()
                                ? streetBend(row, junctionZ + mainStreetHalfWidth(city), -36, city.streetAmplitude(293 + side * 12) / 2) : 0), false, false);
            }
            for (int z = plazaZ - mainStreetHalfWidth(city); z <= plazaZ + mainStreetHalfWidth(city); z++) {
                for (int x = -CIVIC_AVENUE_X - mainStreetHalfWidth(city); x <= CIVIC_AVENUE_X + mainStreetHalfWidth(city); x++) {
                    city.paveStreetCell(x, z, market, false, null, false);
                }
            }
            return;
        }
        for (int z = junctionZ - 2; z <= junctionZ + 2; z++) {
            for (int x = -33; x <= 33; x++) {
                city.paveStreetCell(x, z, junctionY, false, null, false);
            }
        }
        for (int side : new int[]{-1, 1}) {
            IntUnaryOperator center = z -> side * (32 - Math.max(0, z - 24) / 2
                    + (city.terrain.wide() ? streetBend(z, junctionZ + 2, MARKET_EDGE_NORTH, 6) : 0));
            // Finish grading before the plaza overlaps the inner edge of either approach.
            int flatLanding = city.terrain.connectedFrontages() ? MARKET_EDGE_NORTH - 6 : MARKET_EDGE_NORTH;
            city.paveStreet(junctionZ + 2, flatLanding, junctionY, market, center, false, false);
            for (int z = flatLanding + 1; z <= MARKET_EDGE_NORTH; z++) {
                city.paveStreetRow(center.applyAsInt(z), z, market, 4, false, null);
            }
        }
    }

    private static int streetBend(int position, int start, int end, int size) {
        double progress = Math.clamp((position - start) / (double) (end - start), 0, 1);
        return (int) Math.round(Math.sin(progress * Math.PI) * Math.sin(progress * Math.PI * 2) * size);
    }

    static BlockPos northGateApproach(MarketTownHeightGrid terrain) {
        int z = landscapeGate(terrain, true) - 22;
        int x = farmApproachX(terrain, landscapeGate(terrain, true), z);
        return terrain.origin().offset(x, 0, z).atY(landscapeY(terrain, x, z, marketSquareFloor(terrain)) + 1);
    }

    static int adaptiveGateDistance(int extent) {
        return (int) Math.round(WIDE_GATE_DISTANCE * MarketTownHeightGrid.adaptiveCityScale(extent));
    }

    static int landscapeGate(MarketTownHeightGrid terrain, boolean north) {
        if (!terrain.wide()) return townGateZ(true, north);
        return landscapeGate(terrain.origin().getX(), terrain.origin().getZ(), terrain.cityScale(), terrain.sixRings(), north);
    }

    static int surveyedGate(int x, int z, int extent, boolean north) {
        return landscapeGate(x, z, MarketTownHeightGrid.adaptiveCityScale(extent) * 1.24, true, north);
    }

    private static int landscapeGate(int x, int z, double scale, boolean sixRings, boolean north) {
        int offset = sixRings ? pathHash(x, z, north ? 233 : 419) % 19 - 9 : 0;
        return (north ? -1 : 1) * ((int) Math.round(WIDE_GATE_DISTANCE * scale) + offset);
    }

    static int fieldReach(MarketTownHeightGrid terrain) {
        return terrain.openCity() ? 288 : terrain.wide() ? 176 : FIELD_REACH;
    }

    static int ruralHalfWidth(MarketTownHeightGrid terrain) {
        return terrain.openCity() ? 244 : 133;
    }

    static boolean inRuralBelt(MarketTownHeightGrid terrain, int x1, int x2, int z1, int z2) {
        if (z1 <= 0 && z2 >= 0) return false;
        int gate = landscapeGate(terrain, z2 < 0), outward = Integer.signum(gate);
        for (int z = z1; z <= z2; z++) {
            int distance = (z - gate) * outward;
            int center = farmApproachX(terrain, gate, z);
            if (distance < 0 || distance > fieldReach(terrain)
                    || Math.max(Math.abs(x1 - center), Math.abs(x2 - center)) > ruralHalfWidth(terrain)) return false;
        }
        return true;
    }

    static int checkpointDistance(MarketTownHeightGrid terrain) {
        if (terrain.openCity()) return fieldReach(terrain) + 28;
        if (terrain.sixRings()) return 198 + Math.floorMod((int) (terrain.origin().asLong() ^ (terrain.origin().asLong() >>> 32)), 21);
        return terrain.wide() ? 195 : OUTER_CHECKPOINT;
    }

    static int outerBorderDistance(MarketTownHeightGrid terrain) {
        return checkpointDistance(terrain) + (terrain.openCity() ? 16 : 0);
    }

    static int outerRoadDistance(MarketTownHeightGrid terrain, int gate) {
        int variety = pathHash(terrain.origin().getX(), terrain.origin().getZ(), gate * 43) % 25;
        return outerBorderDistance(terrain) + (gate < 0 ? 55 : 43) + variety;
    }

    static int farmApproachX(MarketTownHeightGrid terrain, int gate, int z) {
        int direction = Integer.signum(gate);
        if (!terrain.landscaped()) return gradedFarmRoadX(direction, gate, z);
        int distance = Math.max(0, (z - gate) * direction);
        if (distance <= (terrain.ruralSettlements() ? 38 : 14)) return 0;
        int bendStart = terrain.ruralSettlements() ? 38 : 14;
        double phase = (terrain.origin().getX() % 50 + terrain.origin().getZ() % 33) * 0.021;
        if (terrain.contourStreets()) {
            int side = Integer.signum(gate);
            double drift = pathHash(terrain.origin().getX(), terrain.origin().getZ(), gate) % 25 - 12;
            double bend = side * (15 * Math.sin(distance * (side < 0 ? .016 : .019) + phase)
                    + 9 * Math.sin(distance * .009 - phase)) + drift;
            return (int) Math.round(bend * Math.clamp((distance - bendStart) / 62.0, 0, 1));
        }
        double curve = Math.sin(distance * 0.023 + phase) * 14;
        if (terrain.wide()) curve += Math.sin(distance * 0.013 + phase * 2) * 16;
        return (int) Math.round(curve * Math.clamp((distance - bendStart) / 53.0, 0, 1));
    }

    private static void buildCrossStreet(Builder city) {
        Vec3i size = city.templatePlacer.size(MEDIEVAL_BRIDGE);
        if (city.terrain.finishedRoads()) {
            buildSupportedCrossStreet(city, size);
            return;
        }
        if (size == null || size.getX() != 9 || size.getZ() != 39) return;
        int centerZ = 103 + pathHash(city.floor.getX(), city.floor.getZ(), 53) % 11;
        int edge = size.getZ() / 2;
        // The upper route may run east-west where its approaches can reach public streets.
        Direction upper = Direction.SOUTH;
        if (pathHash(city.floor.getX(), city.floor.getZ(), 723) < 45
                && city.canReserve(-edge - 12, edge + 12, centerZ - 4, centerZ + 4)
                && city.canReserve(-4, 4, centerZ - 26, centerZ + 26)
                && Math.abs(city.groundAt(-edge - 12, centerZ) - city.groundAt(edge + 12, centerZ)) <= 9) {
            upper = Direction.EAST;
        }
        Direction lower = upper.getCounterClockWise();
        BlockPos center = new BlockPos(0, 0, centerZ);
        int nearReach = upper == Direction.SOUTH ? Math.min(12, centerZ - edge - MARKET_EDGE_SOUTH) : 12;
        BlockPos near = center.relative(upper, -edge - nearReach);
        BlockPos far = center.relative(upper, edge + 12);
        int nearY = roadOrLandscape(city, near);
        int farY = roadOrLandscape(city, far);
        int landing = Math.floorDiv(nearY + farY, 2);
        int low = landing - 3;
        int base = landing - 5;
        int halfWidth = size.getX() / 2;
        int lowerWidth = upper == Direction.EAST ? 3 : 2;
        int startX = upper == Direction.SOUTH ? -halfWidth : -edge;
        int startZ = centerZ - (upper == Direction.SOUTH ? edge : halfWidth);

        for (int row = -edge; row <= edge; row++) {
            int deck = landing + Math.min(3, (edge - Math.abs(row)) / 2);
            for (int across = -halfWidth; across <= halfWidth; across++) {
                BlockPos cell = center.relative(upper, row).relative(lower, across);
                int x = cell.getX();
                int z = cell.getZ();
                if (Math.abs(row) <= lowerWidth) {
                    city.townFoundation(x, z, low - 1);
                    city.fillAtLevel(x, low, z, x, deck + 5, z, Blocks.AIR.defaultBlockState());
                } else {
                    int bank = city.groundAt(x, z);
                    if (Math.abs(row) >= edge - 5 && bank < base) {
                        city.fillAtLevel(x, bank - 2, z, x, base - 1, z, Blocks.STONE_BRICKS.defaultBlockState());
                    }
                    city.fillAtLevel(x, base, z, x, Math.max(bank, deck + 5), z, Blocks.AIR.defaultBlockState());
                }
            }
        }
        Rotation rotation = upper == Direction.SOUTH ? Rotation.NONE : Rotation.COUNTERCLOCKWISE_90;
        BlockPos anchor = city.floor.offset(startX, base, startZ);
        city.templatePlacer.place(MEDIEVAL_BRIDGE, anchor, rotation, city.bounds, RandomSource.create(anchor.asLong()));

        for (int row = -edge; row <= edge; row++) {
            int rise = edge - Math.abs(row);
            int deck = landing + Math.min(3, rise / 2);
            Direction ascent = rise > 0 && rise <= 6 && rise % 2 == 0 ? (row < 0 ? upper : upper.getOpposite()) : null;
            for (int across = -halfWidth + 1; across < halfWidth; across++) {
                BlockPos cell = center.relative(upper, row).relative(lower, across);
                int x = cell.getX();
                int z = cell.getZ();
                boolean timber = rise >= 7;
                BlockState paving = timber ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
                if (ascent != null) paving = city.roadRise(ascent, false);
                city.setAtLevel(x, deck, z, paving);
                city.fillAtLevel(x, deck + 1, z, x, deck + 3, z, Blocks.AIR.defaultBlockState());
                city.markPaved(x, z, deck);
            }
            // Move the blueprint's inner framework out of the seven-block walking lane.
            if (Math.abs(row) % 8 == 0) {
                for (int side : new int[]{-1, 1}) {
                    BlockPos rail = center.relative(upper, row).relative(lower, side * halfWidth);
                    city.setAtLevel(rail.getX(), deck + 1, rail.getZ(), Blocks.SPRUCE_FENCE.defaultBlockState());
                    city.setAtLevel(rail.getX(), deck + 2, rail.getZ(), Blocks.LANTERN.defaultBlockState());
                }
            }
        }

        for (int side : new int[]{-1, 1}) {
            int end = side < 0 ? nearY : farY;
            int rampLength = side < 0 ? nearReach : 12;
            for (int distance = 1; distance <= rampLength; distance++) {
                int y = landing + Math.round((end - landing) * distance / (float) rampLength);
                BlockPos row = center.relative(upper, side * (edge + distance));
                int previous = landing + Math.round((end - landing) * (distance - 1) / (float) rampLength);
                int next = landing + Math.round((end - landing) * Math.min(rampLength, distance + 1) / (float) rampLength);
                Direction away = side < 0 ? upper.getOpposite() : upper;
                paveBridgeApproach(city, row, lower, 3, y, y > previous ? away : y > next ? away.getOpposite() : null);
            }
            int length = upper == Direction.EAST ? 26 : 31;
            BlockPos outlet = center.relative(lower, side * length);
            int outletY = roadOrLandscape(city, outlet);
            int transition = length - halfWidth;
            for (int distance = 0; distance <= length; distance++) {
                BlockPos row = center.relative(lower, side * distance);
                int y = low + Math.round((outletY - low) * Math.max(0, distance - halfWidth) / (float) transition);
                if (distance > halfWidth) {
                    int previous = low + Math.round((outletY - low) * (distance - halfWidth - 1) / (float) transition);
                    int next = low + Math.round((outletY - low) * Math.min(transition, distance - halfWidth + 1) / (float) transition);
                    Direction away = side < 0 ? lower.getOpposite() : lower;
                    paveBridgeApproach(city, row, upper, lowerWidth, y, y > previous ? away : y > next ? away.getOpposite() : null);
                    continue;
                }
                for (int across = -lowerWidth; across <= lowerWidth; across++) {
                    BlockPos cell = row.relative(upper, across);
                    city.setAtLevel(cell.getX(), low, cell.getZ(), Blocks.POLISHED_ANDESITE.defaultBlockState());
                    city.fillAtLevel(cell.getX(), low + 1, cell.getZ(), cell.getX(), low + 4, cell.getZ(),
                            Blocks.AIR.defaultBlockState());
                    if (across == 0 && distance % 4 == 0) {
                        city.setAtLevel(cell.getX(), low + 1, cell.getZ(), Blocks.LIGHT.defaultBlockState());
                    }
                }
            }
            BlockPos lowerConnection = outlet.relative(lower, side);
            city.connectToRoad(lowerConnection.getX(), lowerConnection.getZ(), 44, outletY);
            if (upper == Direction.EAST) {
                BlockPos upperConnection = center.relative(upper, side * (edge + rampLength + 1));
                city.connectToRoad(upperConnection.getX(), upperConnection.getZ(), 44, end);
            }
        }
        city.reserve(startX, startX + (upper == Direction.SOUTH ? size.getX() : size.getZ()) - 1,
                startZ, startZ + (upper == Direction.SOUTH ? size.getZ() : size.getX()) - 1);
    }

    private static void buildSupportedCrossStreet(Builder city, Vec3i templateSize) {
        int z = 108;
        int edge = 19;
        int first = MARKET_EDGE_SOUTH + 2;
        int last = z + edge + 15;
        if (!city.pavedGrounds.containsKey(ChunkPos.pack(0, first))) return;
        int north = city.roadLevel(0, first);
        int preferred = city.roadLevel(0, z) + 3;
        TownRoadGrades.BridgeProfile profile = null;
        // Find a real street landing. A steep approach needs more room, not a full-block jump.
        for (; last <= 152 && profile == null; last++) {
            if (city.pavedGrounds.containsKey(ChunkPos.pack(0, last))) {
                profile = TownRoadGrades.bridgeProfile(z - first, last - z, north, city.roadLevel(0, last), preferred);
            }
        }
        if (profile == null) return; // Keep the continuous main road if an overpass cannot meet it.
        last--;
        int deckY = TownRoadGrades.pavementY(profile.crown());
        int low = deckY - 6;
        int halfWidth = city.terrain.civicLayout() ? mainStreetHalfWidth(city) + 1 : 4;
        if (templateSize != null && templateSize.getX() == 9 && templateSize.getZ() == 39) {
            BlockPos anchor = city.floor.offset(-templateSize.getX() / 2, deckY - 8, z - edge);
            city.templatePlacer.place(MEDIEVAL_BRIDGE, anchor, Rotation.NONE, city.bounds,
                    RandomSource.create(anchor.asLong()));
        }
        for (int row = first + 1; row < last; row++) {
            int level = profile.levelAt(row - first);
            int y = TownRoadGrades.pavementY(level);
            boolean span = Math.abs(row - z) <= (city.terrain.civicLayout() ? serviceStreetHalfWidth(city) : 2);
            boolean woodDeck = Math.abs(row - z) <= edge;
            for (int x = -halfWidth; x <= halfWidth; x++) {
                long key = ChunkPos.pack(x, row);
                boolean rail = Math.abs(x) == halfWidth && woodDeck;
                int oldY = city.pavedGrounds.getOrDefault(key, y);
                BlockState full = (woodDeck ? Blocks.SPRUCE_PLANKS : Blocks.STONE_BRICKS).defaultBlockState();
                if (!span) {
                    city.paveHalfStep(x, row, rail ? 2 * (y + 1) : level, full);
                } else {
                    BlockState surface = rail || (level & 1) == 0 ? full : Blocks.SPRUCE_SLAB.defaultBlockState();
                    city.setAtLevel(x, y - 1, row, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState()
                            .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
                    city.setAtLevel(x, y, row, surface);
                    city.markPaved(x, row, y);
                    if (!rail && (level & 1) != 0) city.slabRoads.add(key);
                    else city.slabRoads.remove(key);
                }
                // Remove older paving/blueprint trim above the new deck even on a lowered approach.
                city.fillAtLevel(x, y + 1, row, x, Math.max(y + 4, Math.max(oldY, deckY - 1)), row,
                        Blocks.AIR.defaultBlockState());
                if (rail) {
                    city.setAtLevel(x, y + 1, row, Blocks.SPRUCE_FENCE.defaultBlockState());
                    if (Math.floorMod(row - z, 6) == 0) city.setAtLevel(x, y + 2, row, Blocks.LANTERN.defaultBlockState());
                    city.pavedGrounds.remove(key); // A fence is not a walkable connection target.
                }
                city.reserve(x, x, row, row);
            }
        }
        for (int side : new int[]{-1, 1}) {
            int reach = 35;
            while (reach < 53 && Math.abs(city.roadLevel(side * reach, z) - 2 * (low + 1)) > reach - halfWidth) reach++;
            int from = 2 * (low + 1);
            int to = Math.clamp(city.roadLevel(side * reach, z), from - reach + halfWidth, from + reach - halfWidth);
            for (int d = 0; d <= reach; d++) {
                int x = d * side;
                int level = d <= halfWidth ? from : TownRoadGrades.halfStepAt(from, to, d - halfWidth, reach - halfWidth);
                int lowerHalfWidth = city.terrain.civicLayout() ? serviceStreetHalfWidth(city) : 2;
                for (int dz = -lowerHalfWidth; dz <= lowerHalfWidth; dz++) {
                    int row = z + dz;
                    if (d <= halfWidth) {
                        city.townFoundation(x, row, low - 1);
                        city.setAtLevel(x, low, row, Blocks.STONE_BRICKS.defaultBlockState());
                        city.fillAtLevel(x, low + 1, row, x, deckY - 2, row, Blocks.AIR.defaultBlockState());
                        if (dz == 0 && d % 4 == 0) city.setAtLevel(x, low + 1, row, Blocks.LIGHT.defaultBlockState());
                    } else {
                        city.paveHalfStep(x, row, level, Blocks.STONE_BRICKS.defaultBlockState());
                    }
                }
            }
            int endX = side * (reach + 1);
            city.frontages.add(new Frontage(endX, z, TownRoadGrades.pavementY(to)));
        }
    }

    private static int roadOrLandscape(Builder city, BlockPos cell) {
        return city.pavedGrounds.getOrDefault(ChunkPos.pack(cell.getX(), cell.getZ()),
                city.groundAt(cell.getX(), cell.getZ()));
    }

    private static void paveBridgeApproach(Builder city, BlockPos center, Direction across, int halfWidth, int y,
                                           Direction ascent) {
        for (int offset = -halfWidth; offset <= halfWidth; offset++) {
            BlockPos cell = center.relative(across, offset);
            int x = cell.getX();
            int z = cell.getZ();
            if (city.canPaintRoad(x, x, z, z)) {
                BlockState surface = ascent == null ? Blocks.POLISHED_ANDESITE.defaultBlockState()
                        : city.roadRise(ascent, false);
                city.earthwork(x, z, y, 4, surface);
                city.markPaved(x, z, y);
            }
        }
    }

    private static int gradedFarmRoadX(int direction, int gate, int z) {
        int distance = Math.abs(z - gate);
        return distance <= 58 ? 0 : (int) Math.round(farmRoadX(direction, distance) * Math.min(1.0, (distance - 58) / 15.0));
    }

    private static void buildPrimaryRoadNetwork(
            Builder city,
            RandomSource random
    ) {
        int northGate = northGateZ();
        int southGate = southGateZ();
        int seed = random.nextInt();
        RandomSource branches = RandomSource.create(seed ^ 0x910910L);
        if (city.planned) {
            if (city.terrain.connectedFrontages()) return; // Side streets are commissioned by real destinations.
            int north = city.gate(true);
            int south = city.gate(false);
            if (!city.terrain.farmApproaches()) {
                growConnectorRoad(city, 0, north - 30, 0, north - 9, 5, branches);
                growConnectorRoad(city, 0, south + 28, 0, south + 9, 5, branches);
            }
            if (!city.gradedStreets()) {
                growConnectorRoad(city, 0, north + 9, 0, -63, 5, branches);
                growConnectorRoad(city, 0, south - 9, 0, 76, 5, branches);
            }
            if (city.expanded()) {
                for (int side : new int[]{-1, 1}) {
                    growConnectorRoad(city, 0, -112, 31 * side, -104, 4, branches);
                    growConnectorRoad(city, 31 * side, -104, 34 * side, -53, 3, branches);
                    growConnectorRoad(city, 0, 130, 53 * side, 125, 4, branches);
                    growConnectorRoad(city, 53 * side, 125, 99 * side, 137, 3, branches);
                }
            }
            for (int side : new int[]{-1, 1}) {
                int laneX = side * (32 + branches.nextInt(3));
                if (!city.gradedStreets()) {
                    growConnectorRoad(city, 0, -63, laneX, -55, 4, branches);
                    growConnectorRoad(city, laneX, -55, side * 33, -24, 4, branches);
                    growConnectorRoad(city, side * 33, -24, side * 33, 23, 4, branches);
                    growConnectorRoad(city, side * 33, 23, side * 27, 43, 4, branches);
                }
                int[] junction = city.nearestWaypoint(side * 32, -49, 12);
                if (junction != null) {
                    growRoadBranch(city, junction[0], junction[1], side < 0 ? 3.10 : 0.10, 2, 3, branches);
                }
                growConnectorRoad(city, side * 31, 18, side * 80, 27, 3, branches);
                growConnectorRoad(city, side * 30, 71, side * 65, 82, 3, branches);
                if (city.terrain.wide()) {
                    growConnectorRoad(city, side * 36, -73, side * 118, -90, 5, branches);
                    growConnectorRoad(city, side * 118, -90, side * 126, -19, 5, branches);
                    growConnectorRoad(city, side * 126, -19, side * 78, 25, 5, branches);
                    growConnectorRoad(city, side * 62, 79, side * 125, 115, 5, branches);
                    growConnectorRoad(city, side * 125, 115, side * 104, 150, 5, branches);
                    growConnectorRoad(city, side * 120, -76, side * 163, -105, 3, branches);
                    growConnectorRoad(city, side * 114, 111, side * 158, 72, 3, branches);
                }
            }
            return;
        }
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
        double tendency = 0;
        while (Math.hypot(targetX - x, targetZ - z) > 5.0 && safety-- > 0) {
            double base = Math.atan2(targetZ - z, targetX - x);
            double turn = (random.nextDouble() - 0.5) * 0.36;
            tendency = tendency * 0.66 + turn;
            double angle = base + (city.planned ? tendency : turn);
            int step = Math.min(
                    8,
                    Math.max(3, (int) Math.round(
                            Math.hypot(targetX - x, targetZ - z)
                    ))
            );
            int nextX = x + (int) Math.round(Math.cos(angle) * step);
            int nextZ = z + (int) Math.round(Math.sin(angle) * step);
            if (!city.planned && !city.insideOrganicBase(nextX, nextZ, 7)) {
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
            if (!city.canExtendLane(nextX, nextZ)) {
                angle += Math.PI * 0.65;
                nextX = x + (int) Math.round(Math.cos(angle) * step);
                nextZ = z + (int) Math.round(Math.sin(angle) * step);
            }
            if (!city.canExtendLane(nextX, nextZ)) {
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
        List<int[]> roadCells = city.planned ? city.waypoints : city.roadCells();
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
            if (!city.planned && city.isRoadJunction(point[0], point[1])) {
                continue;
            }
            int[] tangent = city.planned ? new int[]{point[2], point[3]}
                    : city.roadTangent(point[0], point[1]);
            if (tangent == null) {
                continue;
            }
            double radial = Math.hypot(point[0], point[1] + 4);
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
                    if (placed == 84) {
                        break;
                    }
                }
            }
        }
    }

    private static void placeRoadJunctionPlazas(
            Builder city,
            RandomSource random
    ) {
        if (city.planned) {
            if (!city.landscaped()) city.placeStreetSquaresAndLights();
            return;
        }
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
        int distance = frontHalf + (city.planned ? 4 : 2) + random.nextInt(3);
        int centerX = roadX + normalX * distance;
        int centerZ = roadZ + normalZ * distance;
        if (!city.insideDistrict(centerX, centerZ, 14)) {
            return false;
        }
        int skew = Math.round(microRotation / 10.0F);
        centerX += tangentX * skew;
        centerZ += tangentZ * skew;

        Rotation rotation = city.rotationFor(facing);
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
        if (city.planned) {
            city.addWaypoint(x1, z1, x2 - x1, z2 - z1);
        }
        for (int step = 0; step <= steps; step++) {
            double t = step / (double) steps;
            double envelope = Math.sin(Math.PI * t);
            double lateral = (
                    Math.sin(t * Math.PI * 2.7 + seed * 0.13) * 3.2
                            + Math.sin(t * Math.PI * 5.1 + seed * 0.07) * 1.1
            ) * envelope;
            if (city.planned) {
                lateral *= 0.28;
            }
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
        int radius = Math.max(city.landscaped() && width >= 4 ? 2 : 1, width / 2);
        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                int distance = Math.max(Math.abs(dx), Math.abs(dz));
                if (distance > radius) {
                    continue;
                }
                int hash = pathHash(centerX + dx, centerZ + dz, seed);
                if (!city.landscaped() && distance == radius && hash < 35) {
                    continue;
                }
                int x = centerX + dx;
                int z = centerZ + dz;
                if (!city.canPaintRoad(x, x, z, z)) {
                    continue;
                }
                if (city.planned) {
                    if (style == PathStyle.ALLEY && city.waterDepth(x, z) > 2) {
                        continue;
                    }
                    city.planRoad(x, z, style);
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
        if (city.planned) {
            city.useGroundAt(-28, 28, 49, 103);
        } else {
            city.clear(-42, 42, 1, 8, 47, 106);
        }
        for (int x = -42; x <= 42; x++) {
            for (int z = 47; z <= 106; z++) {
                int fan = Math.abs(x) + Math.max(0, z - 72) / 4;
                BlockState paving = fan > 49
                        ? Blocks.POLISHED_ANDESITE.defaultBlockState()
                        : marketPaving(x, z);
                if (city.planned) {
                    if (fan > 46 || (z < 53 && Math.abs(x) > 29 + (z - 47) * 2)) {
                        continue;
                    }
                    city.earthwork(x, z, city.elevation, 4, paving);
                    city.markPaved(x, z, city.elevation);
                } else {
                    city.set(x, 0, z, paving);
                }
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
        if (!city.planned) {
            city.markRoad(-42, 42, 47, 106);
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
                    city.set(x, 0, z, Blocks.WATER.defaultBlockState());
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
        city.set(0, 15, 0, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        city.set(0, 16, 0, Blocks.CUT_SANDSTONE.defaultBlockState());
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
        Rotation rotation = city.rotationFor(facing);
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
                    city.set(x, 0, z, Blocks.WATER.defaultBlockState());
                }
            }
        }
        city.fill(-1, 1, 1, 5, -1, 1, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        city.fill(-2, 2, 5, 5, -2, 2, Blocks.STONE_BRICK_SLAB.defaultBlockState());
        city.set(0, 6, 0, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        city.set(0, 7, 0, Blocks.CUT_SANDSTONE.defaultBlockState());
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
        city.set(cx - 3, 1, cz - 2, Blocks.SMITHING_TABLE.defaultBlockState());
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
        if (city.planned) {
            for (Frontage frontage : city.frontages) {
                if (city.doorFrontages.contains(frontage)) city.connectDoorFrontage(frontage, 96);
                else city.connectToRoad(frontage.x(), frontage.z(), city.expanded() ? 84 : 64, frontage.y());
            }
            return;
        }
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
        if (city.planned) {
            return;
        }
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
        Rotation rotation = city.rotationFor(facing);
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
        int top = city.planned ? city.sampleGround(x1, x2, z1, z2)
                : city.maxGround(x1, x2, z1, z2);
        if (city.planned && !id.equals(CENTRAL_TRADING_HALL)) {
            if ((spacing == 0 && !city.suitableInfill(x1, x2, z1, z2, top))
                    || !city.buildableLot(x1, x2, z1, z2, top)) {
                return false;
            }
        }
        city.reserve(
                x1 - spacing,
                x2 + spacing,
                z1 - spacing,
                z2 + spacing
        );
        city.prepareFootprint(x1, x2, z1, z2, top, city.planned ? size.getY() + 2 : clearHeight);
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
            if (city.planned) {
                int entryX = facing == Direction.EAST ? x2 + 1 + spacing
                        : facing == Direction.WEST ? x1 - 1 - spacing : (x1 + x2) / 2;
                int entryZ = facing == Direction.SOUTH ? z2 + 1 + spacing
                        : facing == Direction.NORTH ? z1 - 1 - spacing : (z1 + z2) / 2;
                city.frontages.add(new Frontage(entryX, entryZ, top));
                if (spacing > 0) {
                    city.earthwork(entryX - facing.getStepX(), entryZ - facing.getStepZ(), top, 3,
                            Blocks.STONE_BRICKS.defaultBlockState());
                }
            }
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
        Rotation rotation = city.rotationFor(facing);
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
        if (city.planned) {
            x += facing.getAxis() == Direction.Axis.Z ? 3 : 0;
            z += facing.getAxis() == Direction.Axis.X ? 3 : 0;
            if (!city.canDecorateGap(x, z) && city.roadMaskAt(x, z)) {
                return;
            }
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
        return templatePlacer(accessor, Map.of());
    }

    static TemplatePlacer templatePlacer(ServerLevelAccessor accessor,
                                         Map<Identifier, StructureTemplate> fittedTemplates) {
        return templatePlacer(accessor, accessor.getLevel().getStructureTemplateManager(), fittedTemplates);
    }

    static TemplatePlacer templatePlacer(ServerLevelAccessor accessor,
            net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager manager,
            Map<Identifier, StructureTemplate> fittedTemplates) {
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
                    Mirror mirror,
                    BoundingBox chunkBounds,
                    RandomSource random
            ) {
                var fitted = fittedTemplates.get(id);
                var selected = fitted == null ? manager.get(id) : java.util.Optional.of(fitted);
                return selected.map(template -> {
                    StructurePlaceSettings settings = new StructurePlaceSettings()
                            .setRotation(rotation)
                            .setMirror(mirror)
                            .setBoundingBox(chunkBounds)
                            .setIgnoreEntities(true)
                            .setKnownShape(true)
                            .setRandom(random);
                    BlockPos adjusted = template.getZeroPositionWithTransform(
                            origin,
                            mirror,
                            rotation
                    );
                    boolean placed = template.placeInWorld(
                            accessor,
                            adjusted,
                            adjusted,
                            settings,
                            random,
                            2
                    );
                    return placed;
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
        if (city.planned) {
            for (int index = 0; !city.terrain.finishedRoads() && index < TOWER_APPROACHES.length; index++) {
                BlockPos tower = compactTower(city.terrain, index);
                if (city.expanded()) {
                    buildDistrictWatchtower(city, tower, index);
                } else {
                    buildCompactWallTower(city, tower.getX(), tower.getZ(), index == 2 || index == 3);
                }
            }
            buildMainGatehouse(city, city.gate(true));
            buildMainGatehouse(city, city.gate(false));
            if (city.terrain.furnishedFrontages() && !city.terrain.adaptiveLayout()) buildNorthGateLampStation(city);
            if (city.expanded()) {
                if (city.terrain.finishedRoads()) buildOakWallLookouts(city);
                buildWallPatrols(city);
                if (city.terrain.civicLayout() && !city.terrain.adaptiveLayout()) buildWallBatteries(city);
            }
            return;
        }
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

    private static void buildNorthGateLampStation(Builder city) {
        int north = city.gate(true);
        for (int dz : new int[]{13, 16, 19, 22}) {
            int z = north + dz;
            for (int side : new int[]{-1, 1}) {
                for (int distance = 6; distance >= 3; distance--) {
                    int mouth = side * distance;
                    if (!city.connectedPavement.contains(ChunkPos.pack(mouth, z))) continue;
                    int level = city.roadLevel(mouth, z);
                    int height = TownRoadGrades.pavementY(level);
                    // The station stands on a full-block platform within half a step of the street.
                    int outer = mouth + side * 4;
                    boolean clear = true;
                    for (int x = mouth + side; x != outer + side; x += side) {
                        for (int row = z - 1; row <= z + 1; row++) {
                            if (!city.canDecorateGap(x, row) || city.waterDepth(x, row) > 0
                                    || Math.abs(city.groundAt(x, row) - height) > 4) clear = false;
                        }
                    }
                    if (!clear) continue;
                    for (int x = mouth + side; x != outer + side; x += side) {
                        for (int row = z - 1; row <= z + 1; row++) {
                            city.earthwork(x, row, height, 3, Blocks.STONE_BRICKS.defaultBlockState());
                        }
                    }
                    city.reserve(mouth + side, outer, z - 1, z + 1);
                    city.setAtLevel(outer, height + 1, z, ModBlocks.TOWN_NOTICE_BOARD.get().defaultBlockState());
                    city.setAtLevel(outer, height + 1, z + 1, Blocks.CUT_COPPER.waxed().unaffected().defaultBlockState());
                    city.setAtLevel(outer, height + 2, z + 1, Blocks.LANTERN.defaultBlockState());
                    city.setter.sign(city.floor.offset(outer, height + 2, z), new String[]{"北门灯具交接", "值守员 · 伊森"});
                    city.setter.npcPost("gatekeeper", city.floor.offset(outer - side, height + 1, z + 1));
                    return;
                }
            }
        }
    }

    private static void reserveFortifications(Builder city) {
        for (int x = -city.townRadius(); x <= city.townRadius(); x++) {
            for (int z = -city.townRadius(); z <= city.townRadius(); z++) {
                if (!isTownGate(city, x, z) && Math.abs(city.wallDistance(x, z)) <= 6) {
                    city.reserve(x, x, z, z);
                }
            }
        }
        for (int gate : new int[]{city.gate(true), city.gate(false)}) {
            int depth = city.terrain.farmApproaches() ? 9 : 6;
            city.reserve(-13, -5, gate - depth, gate + depth);
            city.reserve(5, 13, gate - depth, gate + depth);
        }
        for (int index = 0; !city.terrain.finishedRoads() && index < TOWER_APPROACHES.length; index++) {
            BlockPos tower = compactTower(city.terrain, index);
            if (city.expanded()) {
                if (city.landscaped()) {
                    city.reserve(tower.getX() - 5, tower.getX() + 5, tower.getZ() - 5, tower.getZ() + 5);
                    continue;
                }
                WatchtowerSite site = watchtowerSite(city, tower);
                if (site != null) {
                    city.reserve(site.minX(), site.maxX(), site.minZ(), site.maxZ());
                }
            } else {
                city.reserve(tower.getX() - 4, tower.getX() + 4, tower.getZ() - 4, tower.getZ() + 4);
            }
        }
    }

    private static boolean isTownGate(Builder city, int x, int z) {
        if (city.terrain.farmApproaches()) {
            return Math.abs(x) <= 13 && Math.min(Math.abs(z - city.gate(true)), Math.abs(z - city.gate(false))) <= 9;
        }
        return Math.abs(x) <= 4 && (Math.abs(z - city.gate(true)) <= 7 || Math.abs(z - city.gate(false)) <= 7);
    }

    private static double wallDistance(int x, int z, boolean expanded) {
        double angle = Math.atan2(z, x);
        double shiftedX = x + 8 * Math.sin(z * 0.021) - 5 * Math.sin(z * 0.053);
        double shiftedZ = z - 6 * Math.sin(x * 0.035);
        int base = expanded ? 146 : 102;
        double cross = base + 7 * Math.sin(angle * 3 + 0.5);
        double side = Math.abs(townGateZ(expanded, z < 0));
        double rounded = Math.pow(Math.abs(shiftedX / cross), 3)
                + Math.pow(Math.abs(shiftedZ / side), 3);
        double distance = Math.cbrt(rounded) * base - base
                + 5 * Math.sin(angle * 5 - 0.8) + 3 * Math.sin(angle * 9 + 1.1);
        if (Math.abs(x) < 30) {
            int gate = townGateZ(expanded, z < 0);
            double transition = Math.max(0, (Math.abs(x) - 12) / 18.0);
            return (z < 0 ? -1 : 1) * (z - gate) * (1 - transition) + distance * transition;
        }
        return distance;
    }

    private static BlockPos compactTower(MarketTownHeightGrid terrain, int index) {
        int[] base = TOWER_APPROACHES[index];
        double angle = Math.atan2(base[1], base[0]);
        double scale = terrain.wide() ? 1.85 * terrain.cityScale() : terrain.expanded() ? 1.43 : 1.0;
        int startX = (int) Math.round(base[0] * scale);
        int startZ = (int) Math.round(base[1] * scale);
        int bestX = startX;
        int bestZ = startZ;
        double best = Math.abs(terrainWallDistance(terrain, bestX, bestZ));
        for (int step = -34; step <= 34; step++) {
            int x = startX + (int) Math.round(Math.cos(angle) * step);
            int z = startZ + (int) Math.round(Math.sin(angle) * step);
            double distance = Math.abs(terrainWallDistance(terrain, x, z));
            if (distance < best) {
                best = distance;
                bestX = x;
                bestZ = z;
            }
        }
        int ground = sampledGround(terrain, bestX - 3, bestX + 3, bestZ - 3, bestZ + 3);
        return new BlockPos(bestX, ground, bestZ);
    }

    static boolean harborConflictsWithTower(MarketTownHeightGrid terrain, int x, int z, Direction seaward) {
        Direction side = seaward.getClockWise();
        for (int index = 0; index < TOWER_APPROACHES.length; index++) {
            BlockPos tower = compactTower(terrain, index);
            int dx = tower.getX() - x;
            int dz = tower.getZ() - z;
            int length = dx * seaward.getStepX() + dz * seaward.getStepZ();
            int offset = dx * side.getStepX() + dz * side.getStepZ();
            if (length >= -32 && length <= 53 && Math.abs(offset) <= 29) return true;
        }
        return false;
    }

    private static int sampledGround(MarketTownHeightGrid terrain, int x1, int x2, int z1, int z2) {
        BlockPos origin = terrain.origin();
        int[] samples = {terrain.surfaceY(origin.getX() + (x1 + x2) / 2, origin.getZ() + (z1 + z2) / 2),
                terrain.surfaceY(origin.getX() + x1, origin.getZ() + z1),
                terrain.surfaceY(origin.getX() + x1, origin.getZ() + z2),
                terrain.surfaceY(origin.getX() + x2, origin.getZ() + z1),
                terrain.surfaceY(origin.getX() + x2, origin.getZ() + z2)};
        java.util.Arrays.sort(samples);
        return samples[2] - origin.getY();
    }

    static double terrainWallDistance(MarketTownHeightGrid terrain, int x, int z) {
        double distance = wallDistance(x, z, terrain.expanded());
        if (terrain.wide()) {
            int gate = landscapeGate(terrain, z < 0);
            double scale = Math.abs(gate) / (double) Math.abs(townGateZ(true, z < 0));
            double width = 1.34 * terrain.cityScale();
            double rounded = wallDistance((int) Math.round(x / width), (int) Math.round(z / scale), true) * width;
            double mix = Math.clamp((Math.abs(x) - 22) / 21.0, 0, 1);
            distance = (z < 0 ? -1 : 1) * (z - gate) * (1 - mix) + rounded * mix;
        }
        if (Math.abs(x) < 29 || Math.abs(distance) > 22) {
            return distance;
        }
        double radius = Math.hypot(x, z);
        double nx = x / radius;
        double nz = z / radius;
        int edgeX = terrain.origin().getX() + (int) Math.round(x - nx * distance);
        int edgeZ = terrain.origin().getZ() + (int) Math.round(z - nz * distance);
        int depth = terrain.waterDepth(edgeX, edgeZ);
        int nearby = terrain.surfaceY(edgeX - (int) Math.round(nx * 12), edgeZ - (int) Math.round(nz * 12));
        int slope = Math.abs(nearby - terrain.surfaceY(edgeX, edgeZ));
        double setback = Math.min(10, depth * 0.8 + Math.max(0, slope - 3) * 0.6);
        return distance + setback * Math.min(1.0, (Math.abs(x) - 29) / 18.0);
    }

    private record WatchtowerSite(BlockPos anchor, Direction outward, Rotation rotation, Vec3i size) {
        BlockPos at(int x, int y, int z) {
            return anchor.offset(districtLocal(new BlockPos(x, y, z), size, rotation));
        }

        int minX() { return Math.min(at(0, 0, -5).getX(), at(size.getX() - 1, 0, size.getZ() - 1).getX()); }
        int maxX() { return Math.max(at(0, 0, -5).getX(), at(size.getX() - 1, 0, size.getZ() - 1).getX()); }
        int minZ() { return Math.min(at(0, 0, -5).getZ(), at(size.getX() - 1, 0, size.getZ() - 1).getZ()); }
        int maxZ() { return Math.max(at(0, 0, -5).getZ(), at(size.getX() - 1, 0, size.getZ() - 1).getZ()); }
    }

    private static WatchtowerSite watchtowerSite(Builder city, BlockPos wall) {
        Vec3i size = city.templatePlacer.size(WATCHTOWER_COTTAGE);
        if (size == null) return null;
        int x = wall.getX();
        int z = wall.getZ();
        Direction outward = Math.abs(x) > Math.abs(z) ? (x < 0 ? Direction.WEST : Direction.EAST)
                : (z < 0 ? Direction.NORTH : Direction.SOUTH);
        Rotation rotation = switch (outward) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        BlockPos shaft = wall.relative(outward, 8);
        int base = city.groundAt(wall.getX(), wall.getZ()) + 2;
        BlockPos anchor = shaft.atY(base).subtract(districtLocal(new BlockPos(6, 0, 4), size, rotation));
        return new WatchtowerSite(anchor, outward, rotation, size);
    }

    private static void buildDistrictWatchtower(Builder city, BlockPos wall, int index) {
        if (city.landscaped()) {
            int x = wall.getX();
            int z = wall.getZ();
            Direction outward = Math.abs(x) > Math.abs(z) ? (x < 0 ? Direction.WEST : Direction.EAST)
                    : (z < 0 ? Direction.NORTH : Direction.SOUTH);
            int deck = patrolDeckY(city, wall);
            BlockPos perch = buildLowLookout(city, x, z, city.groundAt(x, z), deck, outward, true);
            city.setter.npcPost("tower:" + index, city.floor.offset(perch));
            return;
        }
        WatchtowerSite site = watchtowerSite(city, wall);
        if (site == null) return;
        BlockPos shaft = site.at(6, 0, 4);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = shaft.getX() + dx;
                int z = shaft.getZ() + dz;
                int base = city.groundAt(x, z) - Math.max(2, city.waterDepth(x, z) + 1);
                city.fillAtLevel(x, Math.min(base, shaft.getY() - 1), z, x, shaft.getY() - 1, z,
                        Blocks.COBBLED_DEEPSLATE.defaultBlockState());
            }
        }
        for (int x = site.minX(); x <= site.maxX(); x++) {
            for (int z = site.minZ(); z <= site.maxZ(); z++) {
                int bottom = city.wallDistance(x, z) >= -6 && city.wallDistance(x, z) <= 1
                        ? city.groundAt(x, z) + 9 : Math.max(shaft.getY(), city.groundAt(x, z) + 1);
                city.setter.clearAbove(city.floor.getX() + x, city.floor.getY() + bottom, city.floor.getZ() + z);
            }
        }
        BlockPos origin = city.floor.offset(site.anchor());
        if (city.terrain.farmApproaches() && city.templatePlacer.size(MATCHED_WATCHTOWER) != null) {
            city.templatePlacer.place(MATCHED_WATCHTOWER, origin, site.rotation(), city.bounds,
                    RandomSource.create(origin.asLong()));
        } else {
            city.templatePlacer.place(WATCHTOWER_COTTAGE, origin, site.rotation(), city.bounds,
                    RandomSource.create(origin.asLong()));
        }

        // The blueprint's shaft reaches this balcony level. A lookout outside the cottage has a clear shot.
        for (int x = 4; x <= 8; x++) {
            for (int z = -5; z <= 1; z++) {
                setRelative(city, site.at(x, 18, z), Blocks.SPRUCE_PLANKS.defaultBlockState());
                if (z < 1) {
                    setRelative(city, site.at(x, 19, z), Blocks.AIR.defaultBlockState());
                    setRelative(city, site.at(x, 20, z), Blocks.AIR.defaultBlockState());
                }
                if (x == 4 || x == 8 || z == -5 && x != 6) {
                    setRelative(city, site.at(x, 19, z), Blocks.SPRUCE_FENCE.defaultBlockState());
                }
            }
        }
        int landing = city.groundAt(wall.getX(), wall.getZ()) + 5 - site.anchor().getY();
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING,
                site.rotation().rotate(Direction.WEST));
        for (int z = -1; z <= 12; z++) {
            for (int x = 2; x <= 4; x++) {
                setRelative(city, site.at(x, landing, z), Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        for (int y = landing + 1; y <= 19; y++) {
            setRelative(city, site.at(4, y, 0), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
            setRelative(city, site.at(3, y, 0), ladder);
        }
        setRelative(city, site.at(3, 18, -1), Blocks.SPRUCE_PLANKS.defaultBlockState());
        setRelative(city, site.at(4, 19, -1), Blocks.AIR.defaultBlockState());
        setRelative(city, site.at(4, 20, -5), Blocks.LANTERN.defaultBlockState());
        setRelative(city, site.at(8, 20, -5), bannerFacing(site.outward()));
        city.setter.npcPost("tower:" + index, city.floor.offset(site.at(6, 19, -3)));
    }

    private static BlockPos buildLowLookout(Builder city, int cx, int cz, int base,
                                            int deck, Direction front, boolean wall) {
        BlockPos center = new BlockPos(cx, deck, cz);
        Direction across = front.getClockWise();
        for (int u = -2; u <= 2; u++) {
            for (int v = -2; v <= 2; v++) {
                BlockPos cell = center.relative(across, u).relative(front, v);
                int x = cell.getX();
                int z = cell.getZ();
                boolean corner = Math.abs(u) == 2 && Math.abs(v) == 2;
                int bed = city.groundAt(x, z) - city.waterDepth(x, z);
                int deckHere = wall && onWall(city.wallDistance(x, z), true) ? patrolDeckY(city, cell) : deck;
                if (!wall) {
                    city.gradeSurface(x, z, base, 8, Blocks.STONE_BRICKS.defaultBlockState());
                } else if (corner) {
                    city.fillAtLevel(x, Math.min(base, bed) - 2, z, x, deckHere, z,
                            Blocks.STONE_BRICKS.defaultBlockState());
                }
                setRelative(city, cell.atY(deckHere), Blocks.STONE_BRICKS.defaultBlockState());
                if (corner) {
                    city.fillAtLevel(x, deckHere + 1, z, x, deck + 3, z, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                }
                if (v <= -1) {
                    setRelative(city, cell.atY(deck + 4), Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
                }
                if (v == -2 && Math.abs(u) == 2) {
                    setRelative(city, cell.atY(deck + 4), Blocks.LANTERN.defaultBlockState());
                }
            }
        }
        if (!wall) {
            BlockPos ladder = center.relative(front, -1).relative(across, 1);
            BlockPos backing = ladder.relative(across);
            BlockState rung = Blocks.LADDER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, across.getOpposite());
            for (int y = base + 1; y <= deck; y++) {
                setRelative(city, backing.atY(y), Blocks.STONE_BRICKS.defaultBlockState());
                setRelative(city, ladder.atY(y), rung);
            }
        }
        // Position the archer at the open lip, not behind a two-block-deep parapet or inside a post.
        BlockPos post = center.relative(front, 2);
        setRelative(city, post, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        setRelative(city, post.above(), Blocks.AIR.defaultBlockState());
        setRelative(city, post.above(2), Blocks.AIR.defaultBlockState());
        return post.above();
    }

    private static void setRelative(Builder city, BlockPos pos, BlockState state) {
        city.setAtLevel(pos.getX(), pos.getY(), pos.getZ(), state);
    }

    private static int wallSectionCount(MarketTownHeightGrid terrain) {
        if (!terrain.adaptiveLayout()) return TOWER_APPROACHES.length;
        return Math.max(32, (int) Math.ceil(Math.TAU * Math.abs(landscapeGate(terrain, true)) / 56));
    }

    private static BlockPos wallSection(Builder city, int index) {
        if (!city.terrain.adaptiveLayout()) return compactTower(city.terrain, index);
        double angle = (index + 0.5) * Math.TAU / wallSectionCount(city.terrain);
        double x = Math.cos(angle), z = Math.sin(angle);
        int lo = 0, hi = (int) (city.townRadius() * 1.42);
        while (hi - lo > 1) {
            int radius = (lo + hi) / 2;
            if (city.wallDistance((int) Math.round(x * radius), (int) Math.round(z * radius)) < -2.5) lo = radius;
            else hi = radius;
        }
        for (int delta = 0; delta <= 8; delta++) {
            for (int offset : new int[]{delta, -delta}) {
                BlockPos wall = new BlockPos((int) Math.round(x * (lo + offset)), 0, (int) Math.round(z * (lo + offset)));
                if (isPatrolDeck(city, wall)) return wall;
            }
        }
        return null;
    }

    private static void buildOakWallLookouts(Builder city) {
        if (city.templatePlacer.size(OAK_WALL_WATCHTOWER) == null) return;
        for (int index = 0; index < wallSectionCount(city.terrain); index++) {
            BlockPos wall = wallSection(city, index);
            if (wall == null) continue;
            Direction outward = Math.abs(wall.getX()) > Math.abs(wall.getZ())
                    ? (wall.getX() > 0 ? Direction.EAST : Direction.WEST)
                    : (wall.getZ() > 0 ? Direction.SOUTH : Direction.NORTH);
            for (int inset = 0; inset < 7 && !isPatrolDeck(city, wall); inset++) {
                wall = wall.relative(outward.getOpposite());
            }
            if (!isPatrolDeck(city, wall) || harborWallOpening(city, wall.getX(), wall.getZ()) != Integer.MIN_VALUE) continue;
            int deck = patrolDeckY(city, wall);
            BlockPos center = wall.relative(outward, 8).atY(deck);
            if (city.terrain.adaptiveLayout() && city.terrain.harbor() != null) {
                // Respect the full marine corridor, not just the single wall cell.
                boolean gateLane = false;
                for (int d = -5; d <= 15; d++) {
                    for (int across = -6; across <= 6; across++) {
                        var at = wall.relative(outward, d).relative(outward.getClockWise(), across);
                        gateLane |= city.terrain.harbor().inGateLane(at.getX(), at.getZ());
                    }
                }
                if (gateLane) continue;
            }
            for (int d : new int[]{-3, 3}) {
                for (int cross : new int[]{-3, 3}) {
                    BlockPos support = center.relative(outward, d).relative(outward.getClockWise(), cross);
                    int bed = city.groundAt(support.getX(), support.getZ()) - city.waterDepth(support.getX(), support.getZ());
                    city.fillAtLevel(support.getX(), Math.min(bed - 2, deck - 1), support.getZ(),
                            support.getX(), deck - 1, support.getZ(), Blocks.STONE_BRICKS.defaultBlockState());
                }
            }
            placeOakTower(city, OAK_WALL_WATCHTOWER, center, outward.getOpposite());
            for (int d = 1; d <= 6; d++) {
                for (int side = -1; side <= 1; side++) {
                    BlockPos step = wall.atY(deck).relative(outward, d).relative(outward.getClockWise(), side);
                    setRelative(city, step, Blocks.STONE_BRICKS.defaultBlockState());
                    setRelative(city, step.above(), Blocks.AIR.defaultBlockState());
                    setRelative(city, step.above(2), Blocks.AIR.defaultBlockState());
                }
            }
            if (city.terrain.adaptiveLayout()) {
                // The archer stands in front of the eave and the parapet, rather than shooting through either.
                BlockPos stand = center.relative(outward, 6);
                Direction side = outward.getClockWise();
                for (int length = -2; length <= 1; length++) {
                    for (int width = -1; width <= 1; width++) {
                        var at = stand.relative(outward, length).relative(side, width);
                        setRelative(city, at, Blocks.STRIPPED_OAK_WOOD.defaultBlockState());
                        city.setter.clearAbove(city.floor.getX() + at.getX(), city.floor.getY() + deck + 1,
                                city.floor.getZ() + at.getZ());
                        if (width != 0) {
                            setRelative(city, at.above(), Blocks.OAK_FENCE.defaultBlockState());
                            if (length == 0) {
                                int bed = city.nativeGroundAt(at.getX(), at.getZ()) - city.waterDepth(at.getX(), at.getZ());
                                city.fillAtLevel(at.getX(), Math.min(bed - 1, deck - 1), at.getZ(), at.getX(), deck - 1,
                                        at.getZ(), Blocks.STRIPPED_OAK_LOG.defaultBlockState());
                            }
                        }
                    }
                }
                setRelative(city, stand.relative(side, -1).above(2), Blocks.LANTERN.defaultBlockState());
                city.setter.npcPost("wall_archer:" + index, city.floor.offset(stand.above()));
            } else {
                city.setter.npcPost("tower:" + index, city.floor.offset(wall.atY(deck + 1).relative(outward, 2)));
            }
        }
    }

    private static void placeOakTower(Builder city, Identifier template, BlockPos center, Direction front) {
        Vec3i size = city.templatePlacer.size(template);
        Rotation rotation = switch (front) {
            case NORTH -> Rotation.CLOCKWISE_90;
            case EAST -> Rotation.CLOCKWISE_180;
            case SOUTH -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        BlockPos origin = city.floor.offset(center.subtract(districtLocal(new BlockPos(4, 0, 4), size, rotation)));
        city.templatePlacer.place(template, origin, rotation, city.bounds, RandomSource.create(origin.asLong()));
    }

    private static void buildWallPatrols(Builder city) {
        for (int index = 0; index < wallSectionCount(city.terrain); index++) {
            BlockPos wall = wallSection(city, index);
            if (wall == null) continue;
            wall = wall.atY(0);
            Direction tangent = Math.abs(wall.getX()) > Math.abs(wall.getZ()) ? Direction.SOUTH : Direction.EAST;
            BlockPos center = wall.relative(tangent, index % 2 == 0 ? 32 : -32);
            BlockPos start = null;
            double best = Double.POSITIVE_INFINITY;
            for (int dx = -18; dx <= 18; dx++) {
                for (int dz = -18; dz <= 18; dz++) {
                    double distance = dx * dx + dz * dz;
                    BlockPos candidate = center.offset(dx, 0, dz);
                    if (distance < best && isPatrolDeck(city, candidate)) {
                        start = candidate;
                        best = distance;
                    }
                }
            }
            if (start == null) continue;
            Map<BlockPos, BlockPos> previous = new HashMap<>();
            Map<BlockPos, Integer> steps = new HashMap<>();
            var queue = new ArrayDeque<BlockPos>();
            queue.add(start);
            steps.put(start, 0);
            BlockPos end = start;
            while (!queue.isEmpty()) {
                BlockPos from = queue.removeFirst();
                int length = steps.get(from);
                if (length == 28) {
                    end = from;
                    break;
                }
                if (length > steps.get(end)) end = from;
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    BlockPos next = from.relative(direction);
                    if (!steps.containsKey(next) && isPatrolDeck(city, next)
                            && Math.abs(patrolDeckY(city, from) - patrolDeckY(city, next)) <= 1) {
                        previous.put(next, from);
                        steps.put(next, length + 1);
                        queue.addLast(next);
                    }
                }
            }
            if (steps.get(end) < 8) continue;
            List<BlockPos> route = new ArrayList<>();
            for (BlockPos point = end; point != null; point = previous.get(point)) {
                if (steps.get(point) % 5 == 0 || point.equals(end)) {
                    route.add(city.floor.offset(point.atY(patrolDeckY(city, point) + 1)));
                }
            }
            int count = route.size();
            for (int waypoint = count - 2; waypoint > 0; waypoint--) route.add(route.get(waypoint));
            city.setter.npcRoute("wall:" + index, List.copyOf(route));
        }
    }

    private static void buildWallBatteries(Builder city) {
        for (int index = 0; index < 32; index++) {
            double angle = (index + 0.5) * Math.TAU / 32;
            Direction outward = Math.abs(Math.cos(angle)) > Math.abs(Math.sin(angle))
                    ? (Math.cos(angle) > 0 ? Direction.EAST : Direction.WEST)
                    : (Math.sin(angle) > 0 ? Direction.SOUTH : Direction.NORTH);
            int x = (int) Math.round(Math.cos(angle) * (WALL_BASE_RADIUS - 2));
            int z = (int) Math.round(Math.sin(angle) * (WALL_BASE_RADIUS - 2));
            BlockPos station = null;
            int nearest = Integer.MAX_VALUE;
            for (int dx = -26; dx <= 26; dx++) {
                for (int dz = -26; dz <= 26; dz++) {
                    int distance = dx * dx + dz * dz;
                    BlockPos candidate = new BlockPos(x + dx, 0, z + dz);
                    BlockPos muzzle = candidate.relative(outward, 3);
                    if (distance >= nearest || !isPatrolDeck(city, candidate)
                            || !isPatrolDeck(city, candidate.relative(outward.getClockWise(), 2))
                            || harborWallOpening(city, muzzle.getX(), muzzle.getZ()) != Integer.MIN_VALUE
                            || city.wallDistance(muzzle.getX(), muzzle.getZ()) > 1.8) continue;
                    station = candidate;
                    nearest = distance;
                }
            }
            if (station == null) continue;
            int y = patrolDeckY(city, station);
            BlockPos archer = station.relative(outward.getClockWise(), 2);
            city.setter.npcPost("wall_archer:" + index, city.floor.offset(archer.atY(patrolDeckY(city, archer) + 1)));
            if (index % 2 != 0) {
                if (city.terrain.townHallLayout()) {
                    BlockPos flag = station.relative(outward, 3).atY(y + 3);
                    setRelative(city, flag.below(), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
                    setRelative(city, flag, bannerFacing(outward));
                }
                continue;
            }
            BlockPos carriage = station.relative(outward).atY(y + 1);
            setRelative(city, carriage, Blocks.DARK_OAK_PLANKS.defaultBlockState());
            setRelative(city, carriage.above(), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            for (int length = 1; length <= 2; length++) {
                BlockPos barrel = carriage.above().relative(outward, length);
                setRelative(city, barrel, Blocks.POLISHED_BASALT.defaultBlockState()
                        .setValue(RotatedPillarBlock.AXIS, outward.getAxis()));
            }
            setRelative(city, carriage.above().relative(outward, 3), Blocks.DEEPSLATE_TILE_WALL.defaultBlockState());
        }
    }

    private static int harborWallOpening(Builder city, int x, int z) {
        if (city.harborBounds == null) return Integer.MIN_VALUE;
        var harbor = city.terrain.harbor();
        if (harbor.inGateLane(x, z)) return harbor.waterY() - city.floor.getY();
        if (!city.harborBounds.isInside(new BlockPos(x, 0, z))) return Integer.MIN_VALUE;
        Direction seaward = harbor.seaward();
        Direction side = seaward.getClockWise();
        int dx = x - harbor.x();
        int dz = z - harbor.z();
        int length = dx * seaward.getStepX() + dz * seaward.getStepZ();
        int width = Math.abs(dx * side.getStepX() + dz * side.getStepZ());
        if (length >= 19 && width <= 13 || length > city.harborApproachStart && length <= 25
                && width <= harborHalfWidth(length)) {
            return harborDeckY(city, length);
        }
        return Integer.MIN_VALUE;
    }

    private static boolean isPatrolDeck(Builder city, BlockPos pos) {
        int x = pos.getX();
        int z = pos.getZ();
        double distance = city.wallDistance(x, z);
        int opening = harborWallOpening(city, x, z);
        return distance > -4.4 && distance < -0.7
                && (opening == Integer.MIN_VALUE || patrolDeckY(city, pos) >= opening + 4)
                && !(Math.abs(x) < 16 && Math.abs(z - city.gate(z < 0)) < 12);
    }

    private static int patrolDeckY(Builder city, BlockPos pos) {
        return city.landscaped() ? city.wallDeck[pos.getX() + city.townRadius()][pos.getZ() + city.townRadius()]
                : city.groundAt(pos.getX(), pos.getZ()) + 5;
    }

    private static boolean onWall(double distance, boolean expanded) {
        return distance >= (expanded ? -6.0 : -2.5) && distance <= 1.0;
    }

    private static void buildCompactWallTower(Builder city, int x, int z, boolean lookout) {
        city.useGroundAt(x - 3, x + 3, z - 3, z + 3);
        city.pad(x - 3, x + 3, z - 3, z + 3, Blocks.COBBLED_DEEPSLATE.defaultBlockState());
        for (int d : new int[]{-3, 3}) {
            city.fill(x + d, x + d, 1, 9, z - 3, z + 3, Blocks.STONE_BRICKS.defaultBlockState());
            city.fill(x - 3, x + 3, 1, 9, z + d, z + d, Blocks.STONE_BRICKS.defaultBlockState());
        }
        city.fill(x - 3, x + 3, 6, 6, z - 3, z + 3, Blocks.SPRUCE_PLANKS.defaultBlockState());
        city.fill(x - 4, x + 4, 10, 10, z - 4, z + 4, Blocks.STONE_BRICK_SLAB.defaultBlockState());
        if (lookout) {
            city.fill(x - 3, x + 3, 10, 10, z - 3, z + 3, Blocks.STONE_BRICKS.defaultBlockState());
            for (int d : new int[]{-3, 3}) {
                city.fill(x + d, x + d, 11, 11, z - 3, z + 3, Blocks.STONE_BRICK_WALL.defaultBlockState());
                city.fill(x - 3, x + 3, 11, 11, z + d, z + d, Blocks.STONE_BRICK_WALL.defaultBlockState());
            }
            city.set(x - 2, 11, z - 2, Blocks.LANTERN.defaultBlockState());
        } else {
            hipRoof(city, x - 3, x + 3, z - 3, z + 3, 11, Blocks.SPRUCE_PLANKS, Blocks.DEEPSLATE_TILES);
            city.set(x, 15, z, Blocks.LANTERN.defaultBlockState());
        }
        city.set(x, 8, z - 4, ModBlocks.MARKET_BANNER.get().defaultBlockState());
    }

    private static void buildLandscapeWallCell(Builder city, int x, int z, double distance) {
        int ground = city.groundAt(x, z);
        int deck = patrolDeckY(city, new BlockPos(x, 0, z));
        int harbor = harborWallOpening(city, x, z);
        int bottom = ground - Math.max(2, city.waterDepth(x, z));
        if (harbor == Integer.MIN_VALUE) {
            city.fillAtLevel(x, bottom, z, x, ground + 1, z, Blocks.COBBLED_DEEPSLATE.defaultBlockState());
            city.fillAtLevel(x, ground + 2, z, x, deck - 1, z, wallBlock(x, z));
            if (distance > -1.1 && Math.floorMod(x + z, 17) < 2) {
                city.fillAtLevel(x, ground + 2, z, x, deck - 2, z, Blocks.STONE_BRICKS.defaultBlockState());
            }
        } else {
            boolean waterGate = city.terrain.harbor().inGateLane(x, z);
            int clearHeight = waterGate ? 8 : 4;
            city.fillAtLevel(x, harbor + 1, z, x, Math.min(deck - 2, harbor + clearHeight), z, Blocks.AIR.defaultBlockState());
            city.fillAtLevel(x, harbor + clearHeight + 1, z, x, deck - 1, z, Blocks.STONE_BRICKS.defaultBlockState());
        }
        city.setter.clearAbove(city.floor.getX() + x, city.floor.getY() + deck + 1, city.floor.getZ() + z);
        city.setAtLevel(x, deck - 1, z, Blocks.POLISHED_ANDESITE.defaultBlockState());
        city.setAtLevel(x, deck, z, Blocks.SMOOTH_STONE.defaultBlockState());
        if (distance < -4.7 || distance >= -0.15) {
            Block parapet = Math.floorMod(x + z, 5) == 0 ? Blocks.STONE_BRICK_SLAB : Blocks.STONE_BRICK_WALL;
            city.setAtLevel(x, deck + 1, z, parapet.defaultBlockState());
            if (distance >= 0 && Math.floorMod(x - z, 14) == 0) {
                city.setAtLevel(x, deck + 2, z, Blocks.LANTERN.defaultBlockState());
            }
        }
    }

    private static void buildOrganicWall(Builder city) {
        if (city.planned) {
            for (int x = -city.townRadius(); x <= city.townRadius(); x++) {
                for (int z = -city.townRadius(); z <= city.townRadius(); z++) {
                    if (isTownGate(city, x, z)) {
                        continue;
                    }
                    double distance = city.wallDistance(x, z);
                    if (!onWall(distance, city.expanded())) continue;
                    if (city.landscaped()) {
                        buildLandscapeWallCell(city, x, z, distance);
                        continue;
                    }
                    int base = city.groundAt(x, z);
                    int depth = city.waterDepth(x, z);
                    int seawallDeck = harborWallOpening(city, x, z);
                    if (seawallDeck != Integer.MIN_VALUE) {
                        if (base + 5 >= seawallDeck + 4) {
                            city.fillAtLevel(x, seawallDeck + 4, z, x, base + 5, z, Blocks.STONE_BRICKS.defaultBlockState());
                            if (distance >= 0 || distance < -4.8) {
                                city.setAtLevel(x, base + 6, z, Blocks.STONE_BRICK_WALL.defaultBlockState());
                            }
                        }
                        continue;
                    }
                    city.fillAtLevel(x, base - Math.max(depth, 2), z, x, base + 1, z,
                            Blocks.COBBLED_DEEPSLATE.defaultBlockState());
                    city.fillAtLevel(x, base + 2, z, x, base + 5, z, wallBlock(x, z));
                    if (city.terrain.farmApproaches() && distance > -1.2) {
                        int rib = Math.floorMod(x + z, 15);
                        if (rib < 2) {
                            city.fillAtLevel(x, base + 1, z, x, base + 5, z, Blocks.STONE_BRICKS.defaultBlockState());
                        } else {
                            city.setAtLevel(x, base + 4, z, Blocks.POLISHED_ANDESITE.defaultBlockState());
                        }
                    }
                    if (city.expanded()) {
                        city.setter.clearAbove(city.floor.getX() + x, city.floor.getY() + base + 6, city.floor.getZ() + z);
                        city.setAtLevel(x, base + 5, z, city.terrain.farmApproaches()
                                ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
                        if (distance < -4.8) {
                            city.setAtLevel(x, base + 6, z, Blocks.STONE_BRICK_WALL.defaultBlockState());
                        }
                        if (distance >= 0 && Math.floorMod(x - z, 17) == 0) {
                            city.setAtLevel(x, base + 6, z, Blocks.STONE_BRICKS.defaultBlockState());
                            city.setAtLevel(x, base + 7, z, Blocks.LANTERN.defaultBlockState());
                            continue;
                        }
                    }
                    if (distance >= 0 && Math.floorMod(x + z, 4) != 0) {
                        city.setAtLevel(x, base + 6, z, city.terrain.farmApproaches() && Math.floorMod(x + z, 15) < 2
                                ? Blocks.COBBLED_DEEPSLATE_WALL.defaultBlockState() : Blocks.STONE_BRICK_WALL.defaultBlockState());
                    }
                }
            }
            return;
        }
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
                    || (city.planned && (city.waterDepth(x, z) > 0 || !city.isRoadNear(x, z, 24)))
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
                    city.fillGround(x - 3, x + 3, -3, 0, z - 3, z + 3, Blocks.CLAY.defaultBlockState());
                    city.clearGround(x - 2, x + 2, 0, 1, z - 2, z + 2);
                    city.fillGround(x - 2, x + 2, -2, -1, z - 2, z + 2,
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
        if (city.planned) {
            city.pad(cx - 5, cx + 5, cz - 5, cz + 5, Blocks.COBBLED_DEEPSLATE.defaultBlockState());
        }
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
        if (city.expanded() && city.terrain.farmApproaches() && city.templatePlacer.size(TOWN_GATE) != null) {
            buildImportedGate(city, cz);
            return;
        }
        if (city.planned) {
            buildCompactGate(city, cz);
            return;
        }
        int cx = 0;
        int halfDepth = 8;
        city.useGroundAt(cx - 18, cx + 18, cz - halfDepth, cz + halfDepth);
        if (city.planned) {
            city.pad(-18, 18, cz - halfDepth, cz + halfDepth, Blocks.COBBLED_DEEPSLATE.defaultBlockState());
        }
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

    private static void buildImportedGate(Builder city, int gate) {
        Vec3i size = city.templatePlacer.size(TOWN_GATE);
        Rotation rotation = gate < 0 ? Rotation.CLOCKWISE_90 : Rotation.COUNTERCLOCKWISE_90;
        int x1 = -size.getZ() / 2;
        int z1 = gate - size.getX() / 2;
        int ground = city.gradedStreets() ? city.gateGround(gate) : city.sampleGround(-12, 12, gate - 6, gate + 6);
        if (city.landscaped()) {
            buildLandscapeGate(city, gate, size, rotation, x1, z1, ground);
            return;
        }
        int top = ground - (city.gradedStreets() ? 7 : 3);
        city.prepareDistrictFooting(TOWN_GATE, size, rotation, x1, z1, top);
        for (int z = gate - 10; z <= gate + 10; z++) {
            for (int x = -3; x <= 3; x++) {
                city.earthwork(x, z, ground, 4, Blocks.POLISHED_ANDESITE.defaultBlockState());
                city.markPaved(x, z, ground);
            }
        }
        BlockPos anchor = city.floor.offset(x1, top, z1);
        city.templatePlacer.place(TOWN_GATE, anchor, rotation, city.bounds, RandomSource.create(anchor.asLong()));
        for (int z = gate - 9; z <= gate + 9; z++) {
            for (int x = -3; x <= 3; x++) {
                city.fillAtLevel(x, ground + 1, z, x, ground + 3, z, Blocks.AIR.defaultBlockState());
            }
        }
        for (int side : new int[]{-1, 1}) {
            for (int x : new int[]{-7, 7}) {
                int z = gate + side * 10;
                city.earthwork(x, z, ground, 4, Blocks.STONE_BRICKS.defaultBlockState());
                city.setAtLevel(x, ground + 1, z, Blocks.SPRUCE_FENCE.defaultBlockState());
                city.setAtLevel(x, ground + 2, z, bannerFacing(side < 0 ? Direction.NORTH : Direction.SOUTH));
                city.setAtLevel(x, ground + 3, z, Blocks.LANTERN.defaultBlockState());
            }
            for (int distance = 12; distance <= 20; distance++) {
                int x = side * distance;
                int localGround = city.groundAt(x, gate);
                int deck = ground + 6 + (int) Math.round((localGround + 5 - ground - 6) * ((distance - 12) / 8.0));
                for (int dz = -3; dz <= 3; dz++) {
                    int z = gate + dz;
                    city.fillAtLevel(x, Math.min(localGround - 1, deck), z, x, deck, z, Blocks.STONE_BRICKS.defaultBlockState());
                    city.fillAtLevel(x, deck + 1, z, x, deck + 2, z, Blocks.AIR.defaultBlockState());
                    if (Math.abs(dz) == 3) {
                        city.setAtLevel(x, deck + 1, z, Blocks.STONE_BRICK_WALL.defaultBlockState());
                    }
                }
            }
        }
    }

    private static void buildLandscapeGate(Builder city, int gate, Vec3i size, Rotation rotation,
                                           int x1, int z1, int ground) {
        BlockPos anchor = city.floor.offset(x1, ground + 1, z1);
        city.prepareDistrictFooting(TOWN_GATE, size, rotation, x1, z1, ground + 1);
        city.templatePlacer.place(TOWN_GATE, anchor, rotation, city.bounds, RandomSource.create(anchor.asLong()));
        int passageHalfWidth = city.terrain.civicLayout() ? mainStreetHalfWidth(city) : 4;
        for (int z = gate - 10; z <= gate + 10; z++) {
            for (int x = -passageHalfWidth; x <= passageHalfWidth; x++) {
                city.earthwork(x, z, ground, 7, Blocks.POLISHED_ANDESITE.defaultBlockState());
                city.markPaved(x, z, ground);
            }
        }
        for (int sign : new int[]{-1, 1}) {
            for (int distance = passageHalfWidth + 1; distance <= 14; distance++) {
                int x = sign * distance;
                int deck = ground + GATE_WALK_HEIGHT;
                for (int dz = -4; dz <= 4; dz++) {
                    int z = gate + dz;
                    city.fillAtLevel(x, Math.min(ground, city.groundAt(x, z)) - 2, z, x, ground + 7, z,
                            Math.abs(dz) == 4 ? Blocks.POLISHED_ANDESITE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
                    if (distance >= 12) {
                        city.fillAtLevel(x, ground, z, x, deck, z, Blocks.STONE_BRICKS.defaultBlockState());
                    }
                }
            }
        }
        if (city.terrain.gateTown()) {
            // The regular wall omits a 27x19 rectangle here. Tie its two ends to the gate
            // at their actual curved-wall footprint, plus the recessed stone door jambs.
            for (int x = -14; x <= 14; x++) {
                int distance = Math.abs(x);
                if (distance <= passageHalfWidth) continue;
                for (int dz = -9; dz <= 9; dz++) {
                    int z = gate + dz;
                    if (harborWallOpening(city, x, z) != Integer.MIN_VALUE) continue;
                    double wall = city.wallDistance(x, z);
                    boolean tie = distance >= 10 && onWall(wall, true);
                    boolean jamb = distance == passageHalfWidth + 1;
                    if (!tie && !jamb && Math.abs(dz) > 4) continue;
                    int deck = tie ? patrolDeckY(city, new BlockPos(x, 0, z)) : ground + GATE_WALK_HEIGHT;
                    int top = tie ? deck - 1 : jamb ? ground + 10 : ground + 7;
                    city.fillAtLevel(x, Math.min(ground, city.groundAt(x, z)) - 2, z, x, top, z,
                            (jamb ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS).defaultBlockState());
                    if (tie) city.setAtLevel(x, deck, z, Blocks.SMOOTH_STONE.defaultBlockState());
                }
            }
        }
        int interior = -Integer.signum(gate);
        for (int x = -23; x <= 23; x++) {
            int distance = Math.abs(x);
            int flatDeck = ground + GATE_WALK_HEIGHT;
            int wallDeck = patrolDeckY(city, new BlockPos(x, 0, gate));
            int deck = flatDeck + Math.round((wallDeck - flatDeck) * Math.max(0, distance - 14) / 9.0f);
            for (int step = 1; step <= 4; step++) {
                int z = gate + interior * step;
                if (distance >= 12) {
                    city.fillAtLevel(x, Math.min(ground, city.groundAt(x, z)) - 2, z, x, deck - 1, z,
                            Blocks.STONE_BRICKS.defaultBlockState());
                } else {
                    city.setAtLevel(x, deck - 1, z, Blocks.POLISHED_ANDESITE.defaultBlockState());
                }
                city.setAtLevel(x, deck, z, Blocks.SMOOTH_STONE.defaultBlockState());
                city.fillAtLevel(x, deck + 1, z, x, deck + 3, z, Blocks.AIR.defaultBlockState());
                if (step == 4 || step == 1 && distance < 14) {
                    city.setAtLevel(x, deck + 1, z, Blocks.STONE_BRICK_WALL.defaultBlockState());
                }
            }
        }
        for (int side : new int[]{-1, 1}) {
            int face = side < 0 ? z1 - 1 : z1 + size.getX();
            Direction front = side < 0 ? Direction.NORTH : Direction.SOUTH;
            for (int x : new int[]{-6, 6}) {
                for (int y : new int[]{ground + 11, ground + 18}) {
                    city.fillAtLevel(x, y, Math.min(face, gate + side * 6),
                            x, y, Math.max(face, gate + side * 6), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                }
            }
            placeGateInsignia(city, face, ground + 11, front);
            for (int x : new int[]{-7, 7}) {
                int z = gate + side * 11;
                city.earthwork(x, z, ground, 4, Blocks.STONE_BRICKS.defaultBlockState());
                city.setAtLevel(x, ground + 1, z, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
                city.setAtLevel(x, ground + 2, z, bannerFacing(front));
                city.setAtLevel(x + Integer.signum(x), ground + 1, z, Blocks.LANTERN.defaultBlockState());
            }
        }
        if (city.terrain.adaptiveLayout()) {
            for (int x : new int[]{-passageHalfWidth, passageHalfWidth}) for (int dz : new int[]{-3, 0, 3}) {
                city.setAtLevel(x, ground + 5, gate + dz, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
                city.setAtLevel(x, ground + 4, gate + dz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
        }
        int approach = gate + interior * 11;
        for (int x : new int[]{-6, 6}) {
            city.earthwork(x, approach, ground, 3, Blocks.POLISHED_ANDESITE.defaultBlockState());
            city.setter.npcPost("gate:" + gate + ":" + x, city.floor.offset(x, ground + 1, approach));
        }
    }

    private static void placeGateInsignia(Builder city, int z, int bottom, Direction front) {
        if (city.terrain.repairLayout()) {
            int width = 9, height = city.terrain.adaptiveLayout() ? 5 : 4;
            // Backing joins the timber/stone at both sides of the gate; the
            // front surface is a separate, reusable in-world seal sign.
            city.fillAtLevel(-6, bottom, z, 6, bottom, z, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            city.fillAtLevel(-5, bottom, z, 5, bottom + height - 1, z, Blocks.DEEPSLATE_TILES.defaultBlockState());
            city.fillAtLevel(-5, bottom + height, z, 5, bottom + height, z, Blocks.CUT_SANDSTONE.defaultBlockState());
            BlockPos topLeft = new BlockPos(0, bottom + height - 1, z).relative(TownEmblemTile.right(front).getOpposite(), width / 2);
            var rect = new TownEmblemTile.Rectangle(topLeft, front, width, height);
            var state = ModBlocks.TOWN_EMBLEM.get().face(front, true);
            for (int row = 0; row < height; row++) for (int col = 0; col < width; col++) {
                city.setter.emblem(city.floor.offset(rect.target(col, row)), state, new TownEmblemTile(width, height, col, row));
            }
            for (int x : new int[]{-5, 5}) {
                city.setAtLevel(x, bottom, z + front.getStepZ(), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
                city.setAtLevel(x, bottom + 1, z + front.getStepZ(), Blocks.LANTERN.defaultBlockState());
            }
            return;
        }
        int width = LANDSCAPE_CREST[0].length();
        int half = width / 2;
        for (int x = -half - 1; x <= half + 1; x++) {
            for (int row = 0; row <= LANDSCAPE_CREST.length + 1; row++) {
                if (Math.abs(x) == half + 1 && (row == 0 || row == LANDSCAPE_CREST.length + 1)) continue;
                boolean frame = Math.abs(x) == half + 1 || row == 0 || row == LANDSCAPE_CREST.length + 1;
                Block block = Blocks.WOOL.blue();
                if (frame) {
                    block = row == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.CUT_SANDSTONE;
                } else {
                    int column = half + (front == Direction.NORTH ? -x : x);
                    char cell = LANDSCAPE_CREST[LANDSCAPE_CREST.length - row].charAt(column);
                    if (cell == '1') block = Blocks.CUT_SANDSTONE;
                }
                city.setAtLevel(x, bottom + row, z, block.defaultBlockState());
            }
        }
        for (int x : new int[]{-half, half}) {
            city.setAtLevel(x, bottom, z + front.getStepZ(), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            city.setAtLevel(x, bottom + 1, z + front.getStepZ(), Blocks.LANTERN.defaultBlockState());
        }
    }

    private static void buildCompactGate(Builder city, int z) {
        city.useGroundAt(-12, 12, z - 6, z + 6);
        city.pad(-12, 12, z - 6, z + 6, Blocks.COBBLED_DEEPSLATE.defaultBlockState());
        city.clear(-4, 4, 1, 7, z - 7, z + 7);
        city.fill(-4, 4, 0, 0, z - 7, z + 7, Blocks.POLISHED_ANDESITE.defaultBlockState());
        city.fill(-12, -5, 1, 10, z - 6, z + 6, Blocks.STONE_BRICKS.defaultBlockState());
        city.fill(5, 12, 1, 10, z - 6, z + 6, Blocks.STONE_BRICKS.defaultBlockState());
        city.fill(-4, 4, 7, 10, z - 5, z + 5, Blocks.STONE_BRICKS.defaultBlockState());
        for (int face : new int[]{z - 6, z + 6}) {
            city.fill(-10, 10, 11, 11, face, face, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            BlockState banner = bannerFacing(face < z ? Direction.NORTH : Direction.SOUTH);
            if (city.expanded()) {
                int outer = face + Integer.signum(face - z);
                for (int x : new int[]{-9, 9}) {
                    city.set(x, 4, outer, Blocks.STONE_BRICKS.defaultBlockState());
                    city.set(x, 5, outer, banner);
                }
            } else {
                city.set(-9, 5, face, banner);
                city.set(9, 5, face, banner);
            }
        }
        gableRoof(city, 0, z, 12, 6, 15, true, Blocks.DEEPSLATE_TILES);
        for (int face : new int[]{z - 6, z + 6}) {
            city.fill(-8, 8, 8, 15, face, face, Blocks.DARK_OAK_PLANKS.defaultBlockState());
            placeCrest(city, -7, face, 8, true, Blocks.WOOL.blue(), Blocks.WOOL.yellow(), face < z);
        }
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

    private static void buildTownGardens(Builder city, RandomSource random) {
        for (int[] point : new int[][]{{-82, -39}, {84, -31}, {-76, 33}, {87, 48}, {-53, 90}, {55, 89}}) {
            int x = point[0];
            int z = point[1];
            if (!city.insideDistrict(x, z, 8) || !city.canReserve(x - 4, x + 4, z - 4, z + 4)
                    || city.waterDepth(x, z) > 0) {
                continue;
            }
            city.useGroundAt(x - 3, x + 3, z - 3, z + 3);
            buildVegetableGarden(city, x, z);
            city.reserve(x - 4, x + 4, z - 4, z + 4);
        }
        for (int attempt = 0; attempt < 65; attempt++) {
            int x = random.nextInt(191) - 95;
            int z = random.nextInt(189) - 90;
            if (!city.insideDistrict(x, z, 6) || !city.canReserve(x - 2, x + 2, z - 2, z + 2)
                    || city.waterDepth(x, z) > 0 || !city.isRoadNear(x, z, 9)) {
                continue;
            }
            city.useGroundAt(x, x, z, z);
            if (random.nextInt(4) == 0) {
                buildSmallTree(city, x, z, false);
                city.reserve(x - 2, x + 2, z - 2, z + 2);
            } else {
                city.setGround(x, 1, z, flower(random).defaultBlockState());
                city.setGround(x + 1, 1, z, Blocks.AZALEA.defaultBlockState());
            }
        }
    }

    private static void buildFarmApproaches(Builder city, RandomSource random) {
        if (city.terrain.sixRings()) {
            buildOuterFields(city, random);
            return;
        }
        if (city.gradedStreets()) {
            buildWheatBelt(city, random);
            return;
        }
        int firstMill = random.nextInt(WINDMILLS.size());
        int group = 0;
        for (int direction : new int[]{-1, 1}) {
            int gate = city.gate(direction < 0);
            buildApproachRoad(city, gate, direction);
            for (int side : new int[]{-1, 1}) {
                Direction towardRoad = side < 0 ? Direction.EAST : Direction.WEST;
                String mill = WINDMILLS.get((firstMill + group) % WINDMILLS.size());
                if (!placeFarmBuilding(city, mill, gate, direction, side, 28, 52, towardRoad)) {
                    String compactMill = mill.equals("farm_windmill_2") ? "farm_windmill_3" : "farm_windmill_2";
                    placeFarmBuilding(city, compactMill, gate, direction, side, 23, 47, towardRoad);
                }
                if (direction == side) {
                    String cottage = direction < 0 ? "farm_cottage_1" : "farm_cottage_2";
                    if (!placeFarmBuilding(city, cottage, gate, direction, side, 70, 66, towardRoad)) {
                        placeFarmBuilding(city, cottage, gate, direction, -side, 72, 59, towardRoad.getOpposite());
                    }
                }
                for (int field = 0; field < FIELDS_PER_GROUP; field++) {
                    int x = side * (field == 1 ? 56 : 22 + field * 3);
                    int z = gate + direction * (field == 1 ? 42 : 23 + field * 26);
                    buildApproachField(city, x, z, side, group * FIELDS_PER_GROUP + field, random);
                }
                group++;
            }
        }
    }

    private static void buildOuterFields(Builder city, RandomSource random) {
        for (int direction : new int[]{-1, 1}) {
            int gate = city.gate(direction < 0);
            buildApproachRoad(city, gate, direction);
            for (int side : new int[]{-1, 1}) {
                int group = (direction < 0 ? 0 : 2) + (side < 0 ? 0 : 1);
                Direction front = side < 0 ? Direction.EAST : Direction.WEST;
                int[] lanes = {18, 43, 69, 98, 127, 153};
                for (int i = 0; i < lanes.length; i++) {
                    lanes[i] += random.nextInt(11) - 5;
                    buildFieldLane(city, gate, direction, side, lanes[i]);
                }
                for (int i = 0; i < 4; i++) {
                    String cottage = i % 2 == 0 ? "farm_cottage_1" : "barrel_cabin";
                    int d = lanes[1 + i] + random.nextInt(13) - 6;
                    int across = 21 + random.nextInt(43);
                    Direction houseFacing = city.terrain.civicCrossroads() ? (i % 2 == 0 ? Direction.NORTH : Direction.SOUTH) : front;
                    placeFarmBuilding(city, cottage, gate, direction, side, across, d, houseFacing, "farm_home:" + (4 * group + i));
                }
                for (int i = 0; i < lanes.length; i++) {
                    var jobs = new ArrayList<BlockPos>();
                    int stop = i + 1 < lanes.length ? lanes[i + 1] - 1 : fieldReach(city.terrain);
                    for (int strip = 1; strip < FARM_FIELD_EDGES.length; strip++) {
                        int near = FARM_FIELD_EDGES[strip - 1] + (strip > 1 ? 2 : 0);
                        int far = FARM_FIELD_EDGES[strip] - 1 - random.nextInt(9);
                        plantFarmTerraces(city, gate, direction, side, near, far, lanes[i] + 1, stop, jobs);
                    }
                    if (!jobs.isEmpty()) city.setter.npcPost("farmer:" + (6 * group + i), jobs.getFirst());
                }
            }
        }
    }

    private static void buildRoadsideRegistration(Builder city, int gate, int direction, String section) {
        int preferred = direction * (Math.abs(gate) + checkpointDistance(city.terrain));
        int preferredSide = city.layoutInt(661 + direction, 2) == 0 ? -1 : 1;
        for (int retreat = 0; retreat <= 12; retreat++) for (int side : new int[]{preferredSide, -preferredSide}) {
            int z = preferred - direction * retreat;
            int middle = city.approachCenter(gate, z);
            int x = middle + side * 12;
            int lo = Math.min(z, z - 4 * direction), hi = Math.max(z, z - 4 * direction);
            Direction face = side == 1 ? Direction.WEST : Direction.EAST;
            if (!city.canReserve(x - 2, x + 2, lo, hi) || !inRing(city, 5, x - 2, x + 2, lo, hi)) continue;
            int y = city.groundAt(x, z - direction * 2);
            if (!dryPad(city, x, z - direction * 2, 2, 2, y, 5)) continue;
            int cross = z - direction * 2;
            var route = city.planFrontageAtLevel(new TownFrontageRoutes.Cell(x + face.getStepX() * 3, cross),
                    2 * (y + 1), face, 14, x - 2, x + 2, lo, hi, 1);
            if (route == null) continue;
            city.reserve(x - 2, x + 2, lo, hi);
            city.commitFrontage(route);
            for (int px = x - 2; px <= x + 2; px++) for (int pz = lo; pz <= hi; pz++) {
                city.earthwork(px, pz, y, 3, Blocks.STONE_BRICKS.defaultBlockState());
                city.setAtLevel(px, y + 3, pz, Blocks.SPRUCE_SLAB.defaultBlockState());
                if (Math.abs(px - x) == 2 && (pz == lo || pz == hi)) {
                    city.fillAtLevel(px, y + 1, pz, px, y + 2, pz, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                }
            }
            city.setter.sign(city.floor.offset(x + face.getStepX(), y + 1, lo + 1),
                    new String[]{direction < 0 ? "北境登记点" : "南境登记点", "前方外环道路", "请找边境官登记"});
            city.setter.npcRoute("registrar:" + section, List.of(city.floor.offset(x, y + 1, cross),
                    city.floor.offset(x + 2 * face.getStepX(), y + 1, cross)));
            return;
        }
    }

    private static void placeRuralFrontageSign(Builder city, DistrictLot lot, Frontage entry, Direction front) {
        int z = entry.z();
        String village = z < 0 ? "北门外 · 麦溪村" : "南门外 · 南田村";
        String[] label = switch (lot.name()) {
            case "bandel_tavern" -> new String[]{"旅人酒馆", village};
            case "tea_house" -> new String[]{"乡里饭馆", village};
            case "inn" -> new String[]{"乡间旅店", village};
            case "medieval_bakery" -> new String[]{"乡间烘焙坊", village};
            case "jungle_pavilion" -> new String[]{"田边凉亭", village};
            default -> new String[]{village, "民居 " + lot.role().substring(lot.role().lastIndexOf(':') + 1) + " 号"};
        };
        var base = new BlockPos(entry.x(), entry.y(), z);
        for (int offset : new int[]{2, -2, 3, -3, 4, -4}) {
            var post = base.relative(front.getClockWise(), offset);
            int x = post.getX(), pz = post.getZ();
            if (!city.canDecorateGap(x, pz) || city.waterDepth(x, pz) > 0
                    || Math.abs(city.groundAt(x, pz) - entry.y()) > 4) continue;
            city.earthwork(x, pz, entry.y(), 2, Blocks.COARSE_DIRT.defaultBlockState());
            city.setter.sign(city.floor.offset(post.above()), label);
            city.reserve(x, x, pz, pz);
            return;
        }
    }

    private static void buildRuralVillageFlank(Builder city, RandomSource random, int gate, int side,
                                                int group, int[] lanes) {
        int outward = Integer.signum(gate);
        Direction towardRoad = side < 0 ? Direction.EAST : Direction.WEST;
        List<String> homes = List.of("barrel_cabin", "farm_cottage_1", "farm_cottage_2",
                "cherry_farmhouse", "hearth_cottage", "medieval_field_cottage");

        // Put services near the first lanes and give nearby cottages varying setbacks.
        String shop = side == outward ? "bandel_tavern" : "tea_house";
        int villageSquare = (lanes[0] + lanes[1]) / 2;
        if (city.terrain.openCity()) {
            // Rural hamlets are grouped around three different lanes, with fields between them.
            for (int hamlet = 0; hamlet < 3; hamlet++) {
                int lane = lanes[1 + 2 * hamlet];
                int middle = 74 + random.nextInt(68) + 14 * hamlet;
                placeFarmBuilding(city, hamlet == 1 ? shop : "jungle_pavilion", gate, outward, side,
                        middle, lane + 17, towardRoad, "rural_service:" + group + ":" + hamlet);
                for (int lot = 0; lot < 9; lot++) {
                    int across = Math.clamp(middle + (lot - 4) * 17 + random.nextInt(13) - 6, 24, 218);
                    int distance = lane + (lot % 2 == 0 ? -1 : 1) * (12 + random.nextInt(13));
                    String address = "rural_home:" + gateSection(gate) + ":" + ((group % 2) * 27 + hamlet * 9 + lot + 1);
                    String home = homes.get(random.nextInt(homes.size()));
                    Direction front = (distance - lane) * outward > 0 ? Direction.NORTH : Direction.SOUTH;
                    if (!placeFarmBuilding(city, home, gate, outward, side, across, distance, front, address))
                        placeFarmBuilding(city, "barrel_cabin", gate, outward, side, across, distance, front, address);
                }
            }
            return;
        }
        if (!placeFarmBuilding(city, shop, gate, outward, side, 38 + random.nextInt(12),
                villageSquare, towardRoad, "rural_service:" + group)) {
            placeFarmBuilding(city, shop, gate, outward, side, 91, villageSquare,
                    towardRoad, "rural_service:" + group);
        }
        for (int index = 0; index < 6; index++) {
            String home = homes.get((group + index) % homes.size());
            int lane = 1 + index % (lanes.length - 1);
            int distance = lanes[lane] + random.nextInt(23) - 11;
            int across = 21 + random.nextInt(index < 3 ? 35 : 66);
            String address = "rural_home:" + gateSection(gate) + ":" + ((group % 2) * 6 + index + 1);
            Direction front = random.nextBoolean() ? Direction.NORTH : Direction.SOUTH;
            if (!placeFarmBuilding(city, home, gate, outward, side, across, distance, front, address)
                    && !home.equals("barrel_cabin")) {
                placeFarmBuilding(city, "barrel_cabin", gate, outward, side, across, distance, front, address);
            }
        }
        placeFarmBuilding(city, "jungle_pavilion", gate, outward, side, 57 + random.nextInt(36),
                lanes[3] + 5 + random.nextInt(19), towardRoad, "rural_shelter:" + group);
    }

    private static void buildGateVillage(Builder city, RandomSource random, int gate) {
        String section = gateSection(gate);
        int outward = Integer.signum(gate);
        var frontage = new ArrayList<ParcelFront>();
        var villageLanes = new ArrayList<TownFrontageRoutes.Route>();
        for (int band = 0; band < 8; band++) {
            int preferred = 38 + band * 30 + random.nextInt(9) - 4;
            for (int side : new int[]{-1, 1}) {
                for (int delta : new int[]{0, -6, 6, -11, 11}) {
                    int z = gate + outward * (preferred + delta);
                    int x = city.approachCenter(gate, z);
                    var route = city.planVillageStreet(x, z, side);
                    if (route == null) continue;
                    city.commitSettlementStreet(route, 2, false);
                    villageLanes.add(route);
                    city.setter.npcRoute("village_street:" + section + ":" + band + ":" + side, city.streetFootsteps(route));
                    for (int k = 9 + random.nextInt(4); k < route.steps().size(); k += 12 + random.nextInt(5)) {
                        var at = route.steps().get(k).cell();
                        if (city.waterDepth(at.x(), at.z()) != 0) continue;
                        frontage.add(new ParcelFront(at, Direction.NORTH));
                        frontage.add(new ParcelFront(at, Direction.SOUTH));
                    }
                    break;
                }
            }
        }
        // Also serve the existing main street, especially where the first lateral lane cannot leave a ridge.
        for (int d = 29; d <= fieldReach(city.terrain) - 12; d += 11) {
            int z = gate + outward * d, x = city.approachCenter(gate, z);
            if (!city.connectedPavement.contains(ChunkPos.pack(x, z))) continue;
            var at = new TownFrontageRoutes.Cell(x, z);
            frontage.add(new ParcelFront(at, Direction.WEST));
            frontage.add(new ParcelFront(at, Direction.EAST));
        }
        for (int i = frontage.size() - 1; i > 0; i--) java.util.Collections.swap(frontage, i, random.nextInt(i + 1));
        int services = 0, shelters = 0, houses = 0;
        // Reserve the largest public lot first. Small shelters and additional businesses
        // can use the remaining frontage after the housing pass.
        for (var site : frontage) {
            if (placeVillageService(city, site, section, 1)) {
                services++;
                break;
            }
        }
        for (var site : frontage) {
            if (houses >= 64) break;
            String address = "rural_home:" + section + ":" + (houses + 1);
            String home = LARGE_CITY_HOUSES.get(random.nextInt(LARGE_CITY_HOUSES.size()));
            if (placeVillageHouse(city, site, home, address, random, false)) houses++;
        }
        var infill = new ArrayList<>(frontage);
        if (houses < 16) for (var lane : villageLanes) {
            for (int i = 5; i < lane.steps().size(); i += 5) {
                var at = lane.steps().get(i).cell();
                if (city.waterDepth(at.x(), at.z()) > 0) continue;
                infill.add(new ParcelFront(at, Direction.NORTH));
                infill.add(new ParcelFront(at, Direction.SOUTH));
            }
        }
        if (houses < 16) for (int d = 32; d <= fieldReach(city.terrain) - 12; d += 4) {
            int z = gate + outward * d, x = city.approachCenter(gate, z);
            if (!city.connectedPavement.contains(ChunkPos.pack(x, z))) continue;
            var at = new TownFrontageRoutes.Cell(x, z);
            infill.add(new ParcelFront(at, Direction.WEST));
            infill.add(new ParcelFront(at, Direction.EAST));
        }
        if (houses < 16) for (var site : infill) {
            if (houses >= 16) break;
            String address = "rural_home:" + section + ":" + (houses + 1);
            if (placeVillageHouse(city, site, "barrel_cabin", address, random, true)) houses++;
        }
        for (var site : frontage) {
            if (placeVillageFrontage(city, site, "jungle_pavilion", "rural_shelter:" + section + ":1", 7)) {
                shelters++;
                break;
            }
        }
        for (var site : frontage) {
            if (services < 3 && (houses >= 16 || services == 0) && placeVillageService(city, site, section, services + 1)) services++;
            if (shelters < 4 && placeVillageFrontage(city, site, "jungle_pavilion", "rural_shelter:" + section + ":" + (shelters + 1), 7)) shelters++;
            if ((services >= 3 || houses < 16 && services > 0) && shelters >= 4) break;
        }
        if (shelters == 0) {
            for (var site : infill) {
                if (placeVillageRestShelter(city, site, section)) {
                    shelters++;
                    break;
                }
            }
        }
        if (houses < 8 || services == 0 || shelters == 0) TownMarketMod.LOGGER.warn(
                "910 village {} at {} fell short: {} homes, {} services, {} decorations", section, city.floor, houses, services, shelters);
    }

    /** A small roadside shelter when an imported pavilion cannot fit the remaining frontage. */
    private static boolean placeVillageRestShelter(Builder city, ParcelFront site, String section) {
        Direction face = site.front();
        for (int setback : new int[]{8, 12, 16}) {
            int x = site.row().x() - face.getStepX() * setback;
            int z = site.row().z() - face.getStepZ() * setback;
            int y = city.groundAt(x, z);
            if (!inRuralBelt(city.terrain, x - 2, x + 2, z - 2, z + 2)
                    || !city.farmSite(x - 2, x + 2, z - 2, z + 2, y, 4)) continue;
            var mouth = new TownFrontageRoutes.Cell(x + face.getStepX() * 3, z + face.getStepZ() * 3);
            var access = city.planFrontageAtLevel(mouth, 2 * (y + 1), face, 24, x - 2, x + 2, z - 2, z + 2, 1);
            if (access == null) continue;
            city.reserve(x - 2, x + 2, z - 2, z + 2);
            city.commitFrontage(access);
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                city.earthwork(x + dx, z + dz, y, 4, Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
                if (Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                    city.fillAtLevel(x + dx, y + 1, z + dz, x + dx, y + 3, z + dz, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                }
                city.setAtLevel(x + dx, y + 4, z + dz, Blocks.SPRUCE_SLAB.defaultBlockState());
            }
            city.setAtLevel(x, y + 3, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            city.setter.npcRoute("village_rest:" + section, city.streetFootsteps(access));
            return true;
        }
        return false;
    }

    private static boolean placeVillageService(Builder city, ParcelFront site, String section, int number) {
        String address = "rural_service:" + section + ":" + number;
        String first = number % 2 == 1 ? "bandel_tavern" : "tea_house";
        String second = number % 2 == 1 ? "tea_house" : "bandel_tavern";
        return placeVillageFrontage(city, site, first, address, 7)
                || placeVillageFrontage(city, site, second, address, 5)
                || placeVillageFrontage(city, site, "inn", address, 5)
                || placeVillageFrontage(city, site, "medieval_bakery", address, 5);
    }

    private static boolean placeVillageHouse(Builder city, ParcelFront site, String home, String address,
                                             RandomSource random, boolean infill) {
        if (site.front().getAxis() == Direction.Axis.Z) {
            if (infill) return placeVillageFrontage(city, site, home, address, 4)
                    || placeVillageFrontage(city, site, home, address, 8)
                    || placeVillageFrontage(city, site, home, address, 12)
                    || placeVillageFrontage(city, site, home, address, 17);
            return placeVillageFrontage(city, site, home, address, 6 + random.nextInt(5))
                    || placeVillageFrontage(city, site, "barrel_cabin", address, 5);
        }
        // Offset houses from the main road before turning their fronts north or south.
        Direction face = random.nextBoolean() ? Direction.NORTH : Direction.SOUTH;
        int side = -site.front().getStepX();
        for (int across : infill ? new int[]{13, 17, 21, 25, 29, 33, 37, 41} : new int[]{17, 25, 33}) {
            var at = new TownFrontageRoutes.Cell(site.row().x() + side * across, site.row().z());
            if (placeVillageFrontage(city, new ParcelFront(at, face), "barrel_cabin", address, 4)
                    || infill && placeVillageFrontage(city, new ParcelFront(at, face.getOpposite()), "barrel_cabin", address, 4)) return true;
        }
        return false;
    }

    private static boolean placeVillageFrontage(Builder city, ParcelFront site, String name, String role, int setback) {
        Identifier id = templateId((name.equals("inn") ? "civic/" : "imported/") + name);
        Vec3i size = city.templatePlacer.size(id);
        if (size == null) return false;
        Direction front = site.front();
        Rotation rotation = rotationBetween(roadDistrictFront(city, name), front);
        boolean quarter = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        int width = quarter ? size.getZ() : size.getX(), depth = quarter ? size.getX() : size.getZ();
        Direction along = front.getClockWise();
        int distance = (front.getAxis() == Direction.Axis.X ? width : depth) / 2 + setback;
        for (int shift : new int[]{0, -5, 5, -9, 9}) {
            int x = site.row().x() - front.getStepX() * distance + along.getStepX() * shift;
            int z = site.row().z() - front.getStepZ() * distance + along.getStepZ() * shift;
            if (placeDistrictLotAt(city, new DistrictLot(name, x, z, rotation, role), true, id, size, x, z, rotation)) return true;
        }
        return false;
    }

    private static void buildWheatBelt(Builder city, RandomSource random) {
        int firstMill = random.nextInt(WINDMILLS.size());
        for (int direction : new int[]{-1, 1}) {
            int gate = city.gate(direction < 0);
            int end = city.landscaped() ? fieldReach(city.terrain) : city.terrain.extent() - Math.abs(gate) - 2;
            if (city.landscaped() && !city.terrain.civicLayout()) buildBorderCheckpoint(city, gate, direction);
            buildApproachRoad(city, gate, direction);
            if (city.terrain.settledCity()) buildGateVillage(city, RandomSource.create(city.floor.asLong() ^ gate ^ 0x91013L), gate);
            for (int side : new int[]{-1, 1}) {
                int group = (direction < 0 ? 0 : 2) + (side < 0 ? 0 : 1);
                // The first two lanes frame a deeper, non-mirrored village block. A
                // complete tavern or dining-house NBT won't fit between the old lanes.
                int[] lanes = city.terrain.openCity() ? new int[]{42, 91, 124, 160, 200, 238, 274}
                        : city.terrain.ruralSettlements() ? new int[]{40, 94, 116, 137, 157, 174}
                        : city.terrain.wide() ? new int[]{18, 43, 72, 101, 132, 155} : FARM_LANES.clone();
                if (city.landscaped()) {
                    int wiggle = city.terrain.openCity() ? 10 : city.terrain.ruralSettlements() ? 2 : 6;
                    for (int i = 0; i < lanes.length; i++) lanes[i] += random.nextInt(2 * wiggle + 1) - wiggle;
                }
                if (!city.terrain.settledCity()) for (int distance : lanes) buildFieldLane(city, gate, direction, side, distance);
                Direction towardRoad = side < 0 ? Direction.EAST : Direction.WEST;
                String mill = WINDMILLS.get((firstMill + group) % WINDMILLS.size());
                int millDistance = city.landscaped() ? lanes[1 + random.nextInt(3)] + random.nextInt(9) - 4 : 46;
                int millAcross = city.landscaped() ? 63 + random.nextInt(66) : 136;
                if (!placeFarmBuilding(city, mill, gate, direction, side, millAcross, millDistance, towardRoad)
                        && !placeFarmBuilding(city, "farm_windmill_2", gate, direction, side, 122, millDistance, towardRoad)) {
                    placeFarmBuilding(city, "farm_windmill_3", gate, direction, side, 63, end - 7, towardRoad);
                }
                if (city.terrain.ruralSettlements()) {
                    if (!city.terrain.settledCity()) buildRuralVillageFlank(city, random, gate, side, group, lanes);
                } else if (direction == side || city.landscaped()) {
                    String cottage = (city.landscaped() ? random.nextBoolean() : direction == side)
                            ? "farm_cottage_1" : "farm_cottage_2";
                    String home = city.landscaped() ? "home:" + (CITY_HOUSEHOLDS + group) : null;
                    int houseAcross = city.landscaped() ? 37 + random.nextInt(92) : 139;
                    int houseDistance = city.landscaped() ? lanes[random.nextInt(lanes.length)] : 68;
                    String variant = city.terrain.civicLayout() ? neighborhoodVariant(city, side * houseAcross,
                            gate + direction * houseDistance, 631) : null;
                    boolean placed = variant != null && placeFarmBuilding(city, variant, gate, direction, side,
                            houseAcross, houseDistance, towardRoad, variant.equals("jungle_pavilion") ? null : home);
                    if (!placed) placeFarmBuilding(city, cottage, gate, direction, side, houseAcross, houseDistance, towardRoad, home);
                }
                if (city.terrain.wide()) {
                    if (!city.terrain.ruralSettlements()) {
                        placeFarmBuilding(city, "barrel_cabin", gate, direction, side, 24 + random.nextInt(18),
                                117 + random.nextInt(34), towardRoad, "home:" + (CITY_HOUSEHOLDS + FARM_GROUPS + group));
                        placeFarmBuilding(city, city.terrain.repairLayout() ? "cherry_farmhouse" : "medieval_field_cottage",
                                gate, direction, side, 61 + random.nextInt(24), 135 + random.nextInt(24), towardRoad);
                    }
                    placeFarmBuilding(city, WINDMILLS.get((firstMill + group + 2) % WINDMILLS.size()),
                            gate, direction, side, 95 + random.nextInt(15), 145 + random.nextInt(20), towardRoad);
                }
                int workersPerGroup = lanes.length + 1;
                for (int band = 0; band < lanes.length; band++) {
                    int start = lanes[band] + 1;
                    int stop = band + 1 < lanes.length ? lanes[band + 1] - 1 : end;
                    List<BlockPos> jobs = new ArrayList<>();
                    int[] fieldEdges = city.terrain.openCity() ? new int[]{15, 44, 81, 121, 156, 198, 244} : FARM_FIELD_EDGES;
                    int near = fieldEdges[0];
                    for (int strip = 1; strip < fieldEdges.length; strip++) {
                        int far = fieldEdges[strip] - 1;
                        if (city.landscaped()) {
                            far += strip == fieldEdges.length - 1 ? -random.nextInt(16) : random.nextInt(19) - 9;
                        }
                        plantFarmTerraces(city, gate, direction, side, near, far, start, stop, jobs);
                        near = far + (city.landscaped() ? 2 : 1);
                    }
                    if (!jobs.isEmpty()) {
                        int worker = group * workersPerGroup + band;
                        city.setter.npcPost("farmer:" + worker, jobs.getFirst());
                        if (band == 1 && jobs.size() >= 3) {
                            city.setter.npcPost("farmer:" + (group * workersPerGroup + lanes.length), jobs.getLast());
                        }
                    }
                }
            }
        }
    }

    private static String gateSection(int gate) {
        return gate < 0 ? "north" : "south";
    }

    private static void buildMatchedGateDefenses(Builder city) {
        int north = city.gate(true);
        int south = city.gate(false);
        for (int side : new int[]{-1, 1}) {
            for (int halfLength : new int[]{6, 5, 4}) {
                if (buildMatchedInspectionPlatforms(city, north, south, side, halfLength)) break;
            }
            buildMatchedRoadWatchtowers(city, north, south, side, 29, "gate_archer:");
            buildMatchedRoadWatchtowers(city, north, south, side, checkpointDistance(city.terrain), "checkpoint_archer:");
        }
        // The west platform holds the registrar at both gates. The east platform
        // has the same covered inspection bay and the same three watch posts.
        for (int gate : new int[]{north, south}) buildOuterRoadPatrol(city, gate, Integer.signum(gate), gateSection(gate));
    }

    private static boolean buildMatchedInspectionPlatforms(Builder city, int north, int south, int side,
                                                            int halfLength) {
        for (int width : new int[]{8, 7, 6}) {
            for (int distance : new int[]{18, 19, 20, 17, 21, 16, 22, 23, 24, 15}) {
                GatePlatform a = planGateInspectionPlatform(city, north, side, distance, halfLength, width);
                if (a == null) continue;
                GatePlatform b = planGateInspectionPlatform(city, south, side, distance, halfLength, width);
                if (b == null) continue;
                buildInspectionBay(city, a);
                buildInspectionBay(city, b);
                return true;
            }
        }
        return false;
    }

    private static void buildInspectionBay(Builder city, GatePlatform pad) {
        BlockPos guard = placeGateInspectionPlatform(city, pad);
        int side = pad.side();
        String section = gateSection(pad.gate());
        city.setter.npcPost("gate_guard:" + section + ":inspection:" + side, guard);
        if (side < 0) city.setter.npcPost("gate_registrar:" + section, guard.offset(-2 * side, 0, 0));

        int x = pad.outer();
        int z = pad.centerZ();
        int top = Integer.MIN_VALUE;
        for (int dz = -2; dz <= 2; dz++) {
            top = Math.max(top,
                    TownRoadGrades.pavementY(city.roadLevel(x - side, z + dz)));
        }
        int roof = top + 5;
        for (int dz = -2; dz <= 2; dz++) {
            for (int inset = 0; inset < 3; inset++) {
                city.setAtLevel(x - side * inset, roof, z + dz, Blocks.DARK_OAK_SLAB.defaultBlockState());
            }
            if (Math.abs(dz) == 2) {
                int foot = TownRoadGrades.pavementY(city.roadLevel(x - side, z + dz));
                city.setAtLevel(x, foot, z + dz, Blocks.STONE_BRICKS.defaultBlockState());
                city.fillAtLevel(x, foot + 1, z + dz, x, roof - 1, z + dz, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
            }
        }
        city.setAtLevel(x - side, roof - 1, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        city.setter.sign(city.floor.offset(x, guard.getY() - city.floor.getY(), z),
                new String[]{section.equals("north") ? "北门检查平台" : "南门检查平台",
                        side < 0 ? "入城登记" : "城门警戒"});
        for (int offset : new int[]{-2, 2}) {
            int row = z + Integer.signum(pad.gate()) * offset;
            city.setter.npcPost("gate_guard:" + section + ":inspection:" + side + ":" + offset,
                    city.pavedPost(x - 2 * side, row, 0));
        }
    }

    private static void buildMatchedRoadWatchtowers(Builder city, int north, int south, int side,
                                                      int preferred, String postPrefix) {
        if (city.templatePlacer.size(OAK_WATCHTOWER) == null) return;
        for (int offset : new int[]{0, 4, -4, 8, -8, 12}) {
            int distance = preferred + offset;
            int nz = north - distance, sz = south + distance;
            int nx = city.approachCenter(north, nz), sx = city.approachCenter(south, sz);
            for (int separation : new int[]{18, 23, 28}) {
                if (!roadWatchtowerFits(city, nx + side * separation, nz)
                        || !roadWatchtowerFits(city, sx + side * separation, sz)) continue;
                placeRoadWatchtower(city, nx, nz, side, separation, postPrefix + "north:" + side, null);
                placeRoadWatchtower(city, sx, sz, side, separation, postPrefix + "south:" + side, null);
                return;
            }
        }
    }

    private static boolean roadWatchtowerFits(Builder city, int x, int z) {
        if (!city.canReserve(x - 4, x + 4, z - 4, z + 4)) return false;
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            if (!city.canDecorateGap(x + dx, z + dz)) return false;
        }
        return true;
    }

    private static void buildGateTowerPair(Builder city, int gate) {
        int direction = Integer.signum(gate);
        int z = gate + direction * 26;
        int middle = city.approachCenter(gate, z);
        String section = direction < 0 ? "north" : "south";
        for (int side : new int[]{-1, 1}) {
            buildRoadWatchtower(city, middle, z, side, "gate_archer:" + section + ":" + side, null);
            int markerX = middle + side * (city.terrain.terraceStreets() ? 15 : 10);
            placeNoticeKiosk(city, new BlockPos(markerX, city.groundAt(markerX, z), z - direction * 6),
                    direction < 0 ? Direction.NORTH : Direction.SOUTH,
                    new String[]{direction < 0 ? "北门" : "南门", "内城入口",
                            city.terrain.gateTown() ? "访客请找城门门卫登记" : "访客请先到边境登记"});
        }
    }

    private static void buildRoadWatchtower(Builder city, int roadX, int z, int side, String archer, String registrar) {
        if (city.templatePlacer.size(OAK_WATCHTOWER) == null) return;
        for (int separation : new int[]{18, 23, 28}) {
            int x = roadX + side * separation;
            if (!city.canReserve(x - 4, x + 4, z - 4, z + 4)) continue;
            placeRoadWatchtower(city, roadX, z, side, separation, archer, registrar);
            return;
        }
    }

    private static void placeRoadWatchtower(Builder city, int roadX, int z, int side, int separation,
                                            String archer, String registrar) {
        Direction front = side < 0 ? Direction.EAST : Direction.WEST;
        int ground = city.pavedGrounds.getOrDefault(ChunkPos.pack(roadX, z), city.groundAt(roadX, z));
        int x = roadX + side * separation;
        city.reserve(x - 4, x + 4, z - 4, z + 4);
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                city.gradeSurface(x + dx, z + dz, ground, 3, Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        BlockPos center = new BlockPos(x, ground, z);
        placeOakTower(city, OAK_WATCHTOWER, center, front);
        if (city.terrain.repairLayout()) placeBuildingFlag(city, center.relative(front, 5).relative(front.getCounterClockWise(), 3), front);
        BlockPos perch = city.terrain.adaptiveLayout() ? buildPerchAwning(city, center, front) : towerArcherPerch(center, front);
        city.setter.npcPost(archer, city.floor.offset(perch));
        for (int distance = 3; distance <= separation - mainStreetHalfWidth(city); distance++) {
            for (int offset = -1; offset <= 1; offset++) {
                BlockPos approach = center.relative(front, distance).relative(front.getClockWise(), offset);
                if (city.pavedGrounds.containsKey(ChunkPos.pack(approach.getX(), approach.getZ()))
                        || city.terrain.ruralSettlements() && distance > 4
                                && !city.canDecorateGap(approach.getX(), approach.getZ())) continue;
                city.gradeSurface(approach.getX(), approach.getZ(), ground, 3, Blocks.STONE_BRICKS.defaultBlockState());
                city.reserve(approach.getX(), approach.getX(), approach.getZ(), approach.getZ());
            }
        }
        if (registrar != null) buildRegistrarLanding(city, center, front, separation, registrar);
    }

    private static BlockPos buildPerchAwning(Builder city, BlockPos center, Direction front) {
        Direction side = front.getClockWise();
        int deck = center.getY() + 9;
        for (int d = 3; d <= 6; d++) for (int w = -1; w <= 1; w++) {
            var at = center.relative(front, d).relative(side, w).atY(deck);
            setRelative(city, at, Blocks.STRIPPED_OAK_WOOD.defaultBlockState());
            for (int y = 1; y <= 3; y++) setRelative(city, at.above(y), Blocks.AIR.defaultBlockState());
            setRelative(city, at.above(4), Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
            if (w != 0 && d >= 4) setRelative(city, at.above(), Blocks.OAK_FENCE.defaultBlockState());
            if (d == 5 && w != 0) {
                int ground = city.groundAt(at.getX(), at.getZ()) - city.waterDepth(at.getX(), at.getZ());
                if (city.terrain.ruralSettlements()) city.anchorToGround(at.getX(), Math.min(ground, deck) - 2, at.getZ());
                city.fillAtLevel(at.getX(), Math.min(ground - 1, deck - 1), at.getZ(), at.getX(), deck - 1, at.getZ(),
                        Blocks.STRIPPED_OAK_LOG.defaultBlockState());
                for (int height = 2; height <= 3; height++) setRelative(city, at.above(height), Blocks.OAK_FENCE.defaultBlockState());
            }
        }
        return center.relative(front, 6).atY(deck + 1);
    }

    private static BlockPos towerArcherPerch(BlockPos center, Direction front) {
        return center.relative(front.getOpposite()).above(10);
    }

    private static void buildRegistrarLanding(Builder city, BlockPos center, Direction front, int separation, String registrar) {
        Direction across = front.getClockWise();
        BlockPos platform = center.relative(across, 3).relative(front, 4);
        for (int distance = 0; distance <= 8; distance++) {
            int rise = Math.min(3, (8 - distance) / 2);
            BlockPos step = platform.relative(front, distance).above(rise);
            if (distance + 4 >= separation - mainStreetHalfWidth(city)) break;
            city.fillAtLevel(step.getX(), center.getY(), step.getZ(), step.getX(), step.getY() - 1, step.getZ(),
                    Blocks.STONE_BRICKS.defaultBlockState());
            setRelative(city, step, distance >= 2 && distance <= 6 && (distance & 1) == 0
                    ? Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, front.getOpposite())
                    : Blocks.STONE_BRICKS.defaultBlockState());
            setRelative(city, step.above(), Blocks.AIR.defaultBlockState());
            setRelative(city, step.above(2), Blocks.AIR.defaultBlockState());
            city.reserve(step.getX(), step.getX(), step.getZ(), step.getZ());
        }
        BlockPos landing = center.relative(front, separation - mainStreetHalfWidth(city) - 1);
        for (int offset = 0; offset <= 3; offset++) {
            BlockPos edge = landing.relative(across, offset);
            if (city.pavedGrounds.containsKey(ChunkPos.pack(edge.getX(), edge.getZ()))) continue;
            city.gradeSurface(edge.getX(), edge.getZ(), center.getY(), 2, Blocks.STONE_BRICKS.defaultBlockState());
            city.reserve(edge.getX(), edge.getX(), edge.getZ(), edge.getZ());
        }
        landing = landing.above();
        city.setter.npcRoute(registrar, List.of(city.floor.offset(platform.above(4)), city.floor.offset(landing)));
    }

    private static boolean buildGateInspectionPlatforms(Builder city, int gate) {
        int outward = Integer.signum(gate);
        String section = gate < 0 ? "north" : "south";
        boolean hasRegistrar = false;
        for (int side : new int[]{outward, -outward}) {
            BlockPos post = findGateInspectionPlatform(city, gate, side);
            if (post == null) continue;
            city.setter.npcPost("gate_guard:" + section + ":inspection:" + side, post);
            if (!hasRegistrar) {
                // Stand closer to the road than the guard, without occupying a through lane.
                city.setter.npcPost("gate_registrar:" + section, post.offset(-2 * side, 0, 0));
                hasRegistrar = true;
            }
        }
        return hasRegistrar;
    }

    private static BlockPos findGateInspectionPlatform(Builder city, int gate, int side) {
        // Prefer a broad pullout. On a hillside use the largest pad that fits on this flank.
        for (int halfLength : new int[]{6, 5, 4}) {
            for (int width : new int[]{8, 7, 6, 5}) {
                for (int distance : new int[]{18, 20, 17, 19, 16, 21, 22}) {
                    var post = tryGateInspectionPlatform(city, gate, side, distance, halfLength, width);
                    if (post != null) return post;
                }
            }
        }
        return null;
    }

    private static BlockPos tryGateInspectionPlatform(Builder city, int gate, int side, int center,
                                                       int halfLength, int width) {
        var pad = planGateInspectionPlatform(city, gate, side, center, halfLength, width);
        return pad == null ? null : placeGateInspectionPlatform(city, pad);
    }

    private record GatePlatform(int gate, int side, int centerZ, int halfLength, int outer) {}

    private static GatePlatform planGateInspectionPlatform(Builder city, int gate, int side, int center,
                                                           int halfLength, int width) {
        int centerZ = gate + Integer.signum(gate) * center;
        int roadHalfWidth = mainStreetHalfWidth(city);
        int centerEdge = gateRoadEdge(city, gate, centerZ, side, roadHalfWidth);
        if (!city.pavedGrounds.containsKey(ChunkPos.pack(centerEdge, centerZ))
                || (city.roadLevel(centerEdge, centerZ) & 1) != 0) return null;
        int outer = centerEdge;
        for (int dz = -halfLength; dz <= halfLength; dz++) {
            int edge = gateRoadEdge(city, gate, centerZ + dz, side, roadHalfWidth);
            if ((edge - outer) * side > 0) outer = edge;
        }
        // A straight outer edge keeps the full inspection area at bends in the through road.
        outer += width * side;
        int previousLevel = 0;
        int previousEdge = 0;
        for (int dz = -halfLength; dz <= halfLength; dz++) {
            int z = centerZ + dz;
            int edge = gateRoadEdge(city, gate, z, side, roadHalfWidth);
            if (!city.pavedGrounds.containsKey(ChunkPos.pack(edge, z))) return null;
            int level = city.roadLevel(edge, z);
            if (dz > -halfLength && (Math.abs(level - previousLevel) > 1 || Math.abs(edge - previousEdge) > 1)) return null;
            previousLevel = level;
            previousEdge = edge;
            for (int x = edge + side; (outer - x) * side >= 0; x += side) {
                if (!city.canDecorateGap(x, z) || city.waterDepth(x, z) > 0 || city.wallDistance(x, z) <= 1
                        || Math.abs(city.groundAt(x, z) - TownRoadGrades.pavementY(level))
                                > (city.terrain.ruralSettlements() ? 10 : 7)) return null;
            }
        }
        return new GatePlatform(gate, side, centerZ, halfLength, outer);
    }

    private static BlockPos placeGateInspectionPlatform(Builder city, GatePlatform pad) {
        int gate = pad.gate(), side = pad.side(), centerZ = pad.centerZ(), halfLength = pad.halfLength(), outer = pad.outer();
        int roadHalfWidth = mainStreetHalfWidth(city);
        for (int dz = -halfLength; dz <= halfLength; dz++) {
            int z = centerZ + dz;
            int edge = gateRoadEdge(city, gate, z, side, roadHalfWidth);
            int level = city.roadLevel(edge, z);
            for (int x = edge + side; (outer - x) * side >= 0; x += side) {
                boolean end = Math.abs(dz) == halfLength;
                if (end && x == outer) {
                    int y = TownRoadGrades.pavementY(level);
                    city.earthwork(x, z, y, 3, Blocks.STONE_BRICKS.defaultBlockState());
                    placeLowStreetLantern(city, x, z, y);
                } else if (city.terrain.ruralSettlements() && x == outer) {
                    city.earthwork(x, z, TownRoadGrades.pavementY(level), 4, Blocks.STONE_BRICKS.defaultBlockState());
                    city.reserve(x, x, z, z);
                } else {
                    var paving = end || x == outer ? Blocks.STONE_BRICKS : Blocks.POLISHED_ANDESITE;
                    city.paveHalfStep(x, z, level, paving.defaultBlockState());
                }
            }
        }
        return city.pavedPost(outer - side, centerZ, 0);
    }

    private static int gateRoadEdge(Builder city, int gate, int z, int side, int halfWidth) {
        int at = city.approachCenter(gate, z);
        int next = city.approachCenter(gate, z + 1);
        return (side < 0 ? Math.min(at, next) : Math.max(at, next)) + side * halfWidth;
    }

    private static boolean buildGateForecourt(Builder city, int gate) {
        int outward = Integer.signum(gate);
        BlockPos registrar = null;
        for (int distance = 12; distance <= 24; distance++) {
            int z = gate + outward * distance;
            int middle = city.approachCenter(gate, z);
            int margin = Math.min(6, 2 + Math.min(distance - 12, 24 - distance));
            for (int side : new int[]{outward, -outward}) {
                int edge = middle + 4 * side;
                Integer y = city.pavedGrounds.get(ChunkPos.pack(edge, z));
                if (y == null) continue;
                int level = city.roadLevel(edge, z);
                for (int n = 1; n <= margin; n++) {
                    int x = edge + n * side;
                    if (!city.canDecorateGap(x, z) || city.waterDepth(x, z) > 0
                            || Math.abs(city.groundAt(x, z) - y) > 7) break;
                    city.paveHalfStep(x, z, level, (n == margin ? Blocks.STONE_BRICKS : Blocks.POLISHED_ANDESITE).defaultBlockState());
                    if (n == 2 && distance >= 17 && distance <= 20 && registrar == null && (level & 1) == 0) {
                        registrar = city.pavedPost(x, z, 0);
                    }
                    if (n == margin && (distance == 15 || distance == 23)) placeLowStreetLantern(city, x, z, y);
                }
            }
        }
        if (registrar == null) return false;
        city.setter.npcPost("gate_registrar:" + (outward < 0 ? "north" : "south"), registrar);
        return true;
    }

    private static void buildGateSidePosts(Builder city, int gate) {
        int outward = Integer.signum(gate);
        String section = gate < 0 ? "north" : "south";
        for (int side : new int[]{-1, 1}) {
            for (int local : new int[]{-22, -14, 13, 22}) {
                int z = gate + outward * local;
                int middle = city.approachCenter(gate, z);
                BlockPos post = city.pavedPost(middle + side * 3, z, 0);
                if (post != null) city.setter.npcPost("gate_guard:" + section + ":" + side + ":" + local, post);
            }
            // Small open-sided shelter on each usable flank, admitting players from the road side.
            // Sample several setbacks instead of flattening a strip through the surrounding hills.
            for (int local : new int[]{-20, 20, -29, 29, 34, -36}) {
                int z = gate + outward * local;
                int middle = city.approachCenter(gate, z);
                int edge = middle + side * 4;
                Integer y = city.pavedGrounds.get(ChunkPos.pack(edge, z));
                if (y == null || (city.roadLevel(edge, z) & 1) != 0) continue;
                int gap = 5;
                while (gap <= 9 && city.pavedGrounds.containsKey(ChunkPos.pack(middle + side * gap, z))) gap++;
                int x = middle + side * (gap + 3);
                if (!dryPad(city, x, z, 2, 2, y, 4)) continue;
                boolean free = true;
                for (int u = -2; u <= 2; u++) for (int v = -2; v <= 2; v++)
                    free &= city.canDecorateGap(x + u, z + v);
                for (int n = gap; n < gap + 2; n++)
                    free &= city.canDecorateGap(middle + side * n, z);
                if (!free) continue;
                for (int n = gap; n < gap + 2; n++) {
                    int at = middle + side * n;
                    city.paveHalfStep(at, z, 2 * (y + 1), Blocks.POLISHED_ANDESITE.defaultBlockState());
                    city.reserve(at, at, z, z);
                }
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                    int px = x + dx, pz = z + dz;
                    city.earthwork(px, pz, y, 5, Blocks.STONE_BRICKS.defaultBlockState());
                    if (Math.abs(dx) == 2 && Math.abs(dz) == 2)
                        city.fillAtLevel(px, y + 1, pz, px, y + 3, pz, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                    city.setAtLevel(px, y + 4, pz, Blocks.DARK_OAK_SLAB.defaultBlockState()
                            .setValue(SlabBlock.TYPE, SlabType.TOP));
                }
                city.setAtLevel(x + side, y + 1, z + 1, Blocks.BARREL.defaultBlockState());
                city.setAtLevel(x + side, y + 2, z + 1, Blocks.LANTERN.defaultBlockState());
                city.reserve(x - 2, x + 2, z - 2, z + 2);
                city.setter.npcPost("gate_guard:" + section + ":shelter:" + side, city.floor.offset(x, y + 1, z));
                break;
            }
        }
    }

    private static void planGateRegistrar(Builder city, int gate) {
        int direction = Integer.signum(gate);
        int half = mainStreetHalfWidth(city);
        for (int distance : new int[]{16, 19, 22}) {
            int z = gate + direction * distance;
            int middle = city.approachCenter(gate, z);
            for (int side : new int[]{direction, -direction}) {
                int edge = middle + side * half;
                int postX = edge + side * 2;
                if (city.wallDistance(postX, z) <= 1) continue;
                Integer road = city.pavedGrounds.get(ChunkPos.pack(edge, z));
                if (road == null) continue;
                int outer = postX + side;
                if (!city.canReserve(Math.min(edge + side, outer), Math.max(edge + side, outer), z - 1, z + 1)) continue;
                for (int step = 1; step <= 3; step++) for (int dz = -1; dz <= 1; dz++) {
                    int x = edge + step * side;
                    if (city.pavedGrounds.containsKey(ChunkPos.pack(x, z + dz))) continue;
                    city.paveHalfStep(x, z + dz, 2 * (road + 1), Blocks.POLISHED_ANDESITE.defaultBlockState());
                    city.reserve(x, x, z + dz, z + dz);
                }
                String section = gate < 0 ? "north" : "south";
                city.setter.npcPost("gate_registrar:" + section, city.pavedPost(postX, z, 0));
                return;
            }
        }
    }

    private static void buildBorderCheckpoint(Builder city, int gate, int direction) {
        String section = direction < 0 ? "north" : "south";
        Direction outward = direction < 0 ? Direction.NORTH : Direction.SOUTH;
        int z = gate + direction * checkpointDistance(city.terrain);
        int middle = farmApproachX(city.terrain, gate, z);
        int ground = city.pavedGrounds.getOrDefault(ChunkPos.pack(middle, z), city.groundAt(middle, z));
        if (city.terrain.sixRings()) {
            buildRoadsideRegistration(city, gate, direction, section);
            return;
        }
        if (city.terrain.civicLayout()) {
            for (int side : new int[]{-1, 1}) {
                buildRoadWatchtower(city, middle, z, side, "checkpoint_archer:" + section + ":" + side,
                        !city.terrain.gateTown() && side == direction ? "registrar:" + section : null);
                if (city.terrain.gateTown()) continue;
                Direction front = side < 0 ? Direction.EAST : Direction.WEST;
                int markerX = middle + side * 11;
                int markerZ = z + direction * 8;
                placeNoticeKiosk(city, new BlockPos(markerX, city.groundAt(markerX, markerZ), markerZ), front,
                        new String[]{direction < 0 ? "北境登记站" : "南境登记站", "外城边境", "入城前请找守卫登记"});
            }
        } else buildOakCheckpoint(city, middle, z, ground, direction, section);
        for (int side : new int[]{-1, 1}) {
            int x = middle + side * 12;
            Direction towardRoad = side < 0 ? Direction.EAST : Direction.WEST;
            String archerPost = "checkpoint_archer:" + section + ":" + side;
            if (side != direction && !city.terrain.finishedRoads()
                    && city.canReserve(x - 2, x + 2, z - 2, z + 2)) {
                city.reserve(x - 2, x + 2, z - 2, z + 2);
                BlockPos perch = buildLowLookout(city, x, z, ground, ground + 4, towardRoad.getOpposite(), false);
                for (int dz = -1; dz <= 1; dz++) {
                    city.gradeSurface(middle + side * 9, z + dz, ground, 3, Blocks.STONE_BRICKS.defaultBlockState());
                }
                city.setter.npcPost(archerPost, city.floor.offset(perch));
            }
            for (int dz = -2; dz <= 2; dz++) {
                int road = farmApproachX(city.terrain, gate, z + dz);
                int roadGround = city.pavedGrounds.getOrDefault(ChunkPos.pack(road, z + dz), ground);
                for (int u = city.terrain.civicLayout() ? 7 : 6; u <= 8; u++) {
                    if (city.terrain.civicLayout() && city.pavedGrounds.containsKey(ChunkPos.pack(middle + side * u, z + dz))) continue;
                    city.earthwork(middle + side * u, z + dz, u == 6 ? roadGround : ground,
                            3, Blocks.POLISHED_ANDESITE.defaultBlockState());
                }
            }
            if (!city.terrain.gateTown()) {
                city.setter.npcPost("checkpoint:" + section + ":" + side, city.floor.offset(middle + side * 7, ground + 1, z));
                placeBorderMarker(city, gate, z + direction * 7, side, outward, true);
                placeBorderMarker(city, gate, z - direction * 16, side, outward, false);
            }
        }
        buildOuterRoadPatrol(city, gate, direction, section);
    }

    private static void buildOuterRoadPatrol(Builder city, int gate, int direction, String section) {
        List<BlockPos> route = new ArrayList<>();
        int checkpoint = checkpointDistance(city.terrain);
        for (int distance = checkpoint - 94; distance <= checkpoint - 4; distance += 9) {
            int cz = gate + direction * distance;
            int cx = farmApproachX(city.terrain, gate, cz);
            Integer y = city.pavedGrounds.get(ChunkPos.pack(cx, cz));
            if (y != null) route.add(city.floor.offset(cx, y + 1, cz));
        }
        if (route.size() > 1) {
            for (int i = route.size() - 2; i > 0; i--) route.add(route.get(i));
            city.setter.npcRoute("outer_patrol:" + section, List.copyOf(route));
        }
    }


    private static void buildOakCheckpoint(Builder city, int middle, int z, int ground, int side, String section) {
        if (city.templatePlacer.size(OAK_WATCHTOWER) == null) return;
        int x = middle + side * 17;
        Direction front = side < 0 ? Direction.EAST : Direction.WEST;
        if (!city.canReserve(x - 4, x + 4, z - 4, z + 4)) return;
        city.reserve(x - 4, x + 4, z - 4, z + 4);
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                city.gradeSurface(x + dx, z + dz, ground, 17, Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        BlockPos center = new BlockPos(x, ground, z);
        for (int d = 5; d <= 9; d++) {
            for (int cross = -1; cross <= 1; cross++) {
                BlockPos apron = center.relative(front, d).relative(front.getClockWise(), cross);
                city.gradeSurface(apron.getX(), apron.getZ(), ground, 7, Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        placeOakTower(city, OAK_WATCHTOWER, center, front);
        for (int d = 3; d <= 9; d++) {
            int rise = Math.min(3, 9 - d);
            BlockPos tread = center.relative(front, d).above(rise);
            for (int cross = -1; cross <= 1; cross++) {
                BlockPos step = tread.relative(front.getClockWise(), cross);
                if (rise > 1) {
                    city.fillAtLevel(step.getX(), ground + 1, step.getZ(), step.getX(), step.getY() - 1,
                            step.getZ(), Blocks.STONE_BRICKS.defaultBlockState());
                }
                setRelative(city, step, d >= 6 && d <= 8
                        ? Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, front.getOpposite())
                        : Blocks.STONE_BRICKS.defaultBlockState());
                setRelative(city, step.above(), Blocks.AIR.defaultBlockState());
                setRelative(city, step.above(2), Blocks.AIR.defaultBlockState());
            }
        }
        BlockPos home = city.floor.offset(center.relative(front, 4).above(4));
        BlockPos landing = city.floor.offset(center.relative(front, 10).above());
        city.setter.npcRoute("registrar:" + section, List.of(home, landing));
    }

    private static void placeBorderMarker(Builder city, int gate, int z, int side, Direction outward, boolean sign) {
        int road = farmApproachX(city.terrain, gate, z);
        int x = road + side * 7;
        int front = z + outward.getStepZ();
        if (!city.canDecorateGap(x, z) || sign && !city.canDecorateGap(x, front)) return;
        int ground = city.pavedGrounds.getOrDefault(ChunkPos.pack(road, z), city.groundAt(x, z));
        city.earthwork(x, z, ground, 5, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        city.setAtLevel(x, ground + 1, z, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        city.reserve(x, x, z, z);
        if (!sign) {
            city.setAtLevel(x, ground + 2, z, bannerFacing(outward));
            return;
        }
        city.setAtLevel(x, ground + 2, z, Blocks.GLAZED_TERRACOTTA.blue().defaultBlockState());
        city.setAtLevel(x, ground + 3, z, Blocks.CUT_SANDSTONE.defaultBlockState());
        city.setAtLevel(x, ground + 4, z, Blocks.LANTERN.defaultBlockState());
        city.earthwork(x, front, ground, 3, Blocks.STONE_BRICKS.defaultBlockState());
        city.reserve(x, x, front, front);
        city.setter.sign(city.floor.offset(x, ground + 2, front),
                Blocks.DARK_OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, outward),
                new String[]{"910 菜市场", "沿主路进城", "前方守备岗"}, true);
    }

    private static void buildFieldLane(Builder city, int gate, int direction, int side, int distance) {
        int z = gate + direction * distance;
        int roadX = farmApproachX(city.terrain, gate, z);
        Integer roadY = city.pavedGrounds.get(ChunkPos.pack(roadX, z));
        if (roadY == null || Math.abs(city.groundAt(roadX, z) - roadY) > (city.landscaped() ? 7 : 5)) return;
        if (city.terrain.connectedFrontages()) {
            if (!city.connectedPavement.contains(ChunkPos.pack(roadX, z))) return;
            int level = city.roadLevel(roadX, z);
            int reach = city.terrain.openCity() ? 198 + pathHash(city.floor.getX() + side, city.floor.getZ() + z, 3172) % 41 : 133;
            for (int across = 1; across <= reach; across++) {
                int x = roadX + side * across;
                long key = ChunkPos.pack(x, z);
                if (city.connectedPavement.contains(key)) {
                    int next = city.roadLevel(x, z);
                    if (Math.abs(next - level) > 1) return;
                    level = next;
                    continue;
                }
                int ground = city.groundAt(x, z);
                if (!city.canReserve(x, x, z, z) || city.waterDepth(x, z) != 0 || city.wallDistance(x, z) < 8
                        || Math.abs(2 * (ground + 1) - level) > 14) return;
                level += Integer.signum(2 * (ground + 1) - level);
                city.paveHalfStep(x, z, level, Blocks.STONE_BRICKS.defaultBlockState());
                city.connectedPavement.add(key);
                if (city.terrain.civicCrossroads()) city.streetWidths.put(key, 2 * serviceStreetHalfWidth(city) + 1);
                if (city.terrain.civicLayout()) {
                    for (int width = -serviceStreetHalfWidth(city); width <= serviceStreetHalfWidth(city); width++) {
                        int row = z + width;
                        if (width == 0 || !city.canDecorateGap(x, row) || city.waterDepth(x, row) != 0
                                || city.wallDistance(x, row) < 8) continue;
                        city.paveHalfStep(x, row, level, Blocks.STONE_BRICKS.defaultBlockState());
                        long laneKey = ChunkPos.pack(x, row);
                        city.connectedPavement.add(laneKey);
                        if (city.terrain.civicCrossroads()) city.streetWidths.put(laneKey, 2 * serviceStreetHalfWidth(city) + 1);
                    }
                }
            }
            return;
        }
        int y = roadY;
        for (int across = city.landscaped() ? 6 : 4; across <= 133; across++) {
            int x = roadX + side * across;
            int ground = city.groundAt(x, z);
            if (!city.canReserve(x, x, z, z) || city.waterDepth(x, z) != 0 || city.wallDistance(x, z) < 8
                    || Math.abs(ground - y) > 7) break;
            int nextY = across % 2 == 0 ? y + Integer.signum(ground - y) : y;
            Direction ascent = nextY > y ? (side < 0 ? Direction.WEST : Direction.EAST)
                    : nextY < y ? (side < 0 ? Direction.EAST : Direction.WEST) : null;
            city.paveStreetCell(x, z, nextY, true, ascent, city.terrain.finishedRoads() && ascent != null);
            y = nextY;
        }
    }

    private static void plantFarmTerraces(Builder city, int gate, int direction, int side,
                                          int near, int far, int start, int stop, List<BlockPos> jobs) {
        int width = far - near + 1;
        int depth = stop - start + 1;
        int[][] ground = new int[width][depth];
        int[] heights = new int[width * depth];
        int count = 0;
        for (int d = 0; d < depth; d++) {
            int z = gate + direction * (start + d);
            int roadX = farmApproachX(city.terrain, gate, z);
            for (int a = 0; a < width; a++) {
                int x = roadX + side * (near + a);
                boolean roundedCorner = Math.min(a, width - 1 - a) + Math.min(d, depth - 1 - d) < 2;
                if (roundedCorner || city.wallDistance(x, z) < 8 || city.waterDepth(x, z) != 0
                        || !city.canReserve(x, x, z, z)) {
                    ground[a][d] = Integer.MIN_VALUE;
                } else {
                    ground[a][d] = city.groundAt(x, z);
                    heights[count++] = ground[a][d];
                }
            }
        }
        if (count < 36) return;
        Arrays.sort(heights, 0, count);
        if (heights[count * 4 / 5] - heights[count / 5] > (city.landscaped() ? 4 : 8) && (width >= 16 || depth >= 16)) {
            int xRise = Math.abs(city.groundAt(side * near, gate + direction * (start + depth / 2))
                    - city.groundAt(side * far, gate + direction * (start + depth / 2)));
            int zRise = Math.abs(city.groundAt(side * (near + width / 2), gate + direction * start)
                    - city.groundAt(side * (near + width / 2), gate + direction * stop));
            if (width >= 16 && (depth < 16 || xRise >= zRise)) {
                int middle = (near + far) / 2;
                plantFarmTerraces(city, gate, direction, side, near, middle, start, stop, jobs);
                plantFarmTerraces(city, gate, direction, side, middle + 1, far, start, stop, jobs);
            } else {
                int middle = (start + stop) / 2;
                plantFarmTerraces(city, gate, direction, side, near, far, start, middle, jobs);
                plantFarmTerraces(city, gate, direction, side, near, far, middle + 1, stop, jobs);
            }
            return;
        }
        int top = heights[count / 2];
        boolean[][] field = new boolean[width][depth];
        for (int a = 0; a < width; a++) {
            for (int d = 0; d < depth; d++) {
                field[a][d] = ground[a][d] != Integer.MIN_VALUE && Math.abs(ground[a][d] - top) <= (city.landscaped() ? 3 : 6);
            }
        }
        BlockState tilled = Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE);
        int track = depth / 2;
        java.util.Set<Long> water = new java.util.HashSet<>();
        for (int d = 2; d < depth - 2; d++) {
            if (Math.abs(d - track) <= 1 || d % 4 != 2) continue;
            int z = gate + direction * (start + d);
            int roadX = farmApproachX(city.terrain, gate, z);
            int previousShift = (roadX - farmApproachX(city.terrain, gate, z - direction)) * side;
            int nextShift = (roadX - farmApproachX(city.terrain, gate, z + direction)) * side;
            for (int a = 4; a < width - 1; a += 8) {
                if (farmPlotEdge(field, a, d) || d < track && (a + previousShift == 1 || a + nextShift == 1)
                        || !farmPlotCell(field, a + previousShift, d - 1)
                        || !farmPlotCell(field, a + nextShift, d + 1)) continue;
                water.add(ChunkPos.pack(roadX + side * (near + a), z));
            }
        }
        List<BlockPos> workSpots = new ArrayList<>();
        int crops = 0;
        for (int d = 0; d < depth; d++) {
            int z = gate + direction * (start + d);
            int roadX = farmApproachX(city.terrain, gate, z);
            for (int a = 0; a < width; a++) {
                if (!field[a][d]) continue;
                int x = roadX + side * (near + a);
                boolean edge = farmPlotEdge(field, a, d);
                boolean bank = water.contains(ChunkPos.pack(x - 1, z)) || water.contains(ChunkPos.pack(x + 1, z))
                        || water.contains(ChunkPos.pack(x, z - 1)) || water.contains(ChunkPos.pack(x, z + 1));
                BlockState surface;
                if (d == track || a == 1 && d < track) {
                    surface = Blocks.COARSE_DIRT.defaultBlockState();
                    if (d == track && !edge && a > 1 && farmPlotCell(field, a + side, d)
                            && Math.floorMod(city.floor.getX() + x, 16) != 15) {
                        workSpots.add(new BlockPos(x, top, z));
                    }
                } else if (water.contains(ChunkPos.pack(x, z))) {
                    surface = Blocks.WATER.defaultBlockState();
                } else if (bank) {
                    surface = Blocks.MUD_BRICKS.defaultBlockState();
                } else {
                    surface = !edge && farmPlotIrrigation(water, x, z) ? tilled : Blocks.GRASS_BLOCK.defaultBlockState();
                }
                int cropY = city.landscaped() && edge && !bank
                        ? Math.clamp(ground[a][d], top - 1, top + 1) : top;
                city.farmSurface(x, z, cropY, surface);
                city.reserve(x, x, z, z);
                if (surface == tilled) {
                    int hash = pathHash(x, z, 317);
                    int age = hash < 5 ? 4 + hash % 2 : CropBlock.MAX_AGE;
                    city.setAtLevel(x, top + 1, z, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, age));
                    crops++;
                }
                if (near == FARM_FIELD_EDGES[0] && a == 0 && d > 1 && d < depth - 2
                        && Math.abs(d - track) > 1 && Math.floorMod(start + d + near, 19) < 11) {
                    city.setAtLevel(x, top + 1, z, Blocks.SPRUCE_FENCE.defaultBlockState());
                }
            }
        }
        if (city.landscaped() && crops >= 40) {
            int d = track + 1;
            int z = gate + direction * (start + d);
            int roadX = farmApproachX(city.terrain, gate, z);
            int lastLamp = -99;
            for (int a = 2; a < width - 1; a++) {
                int x = roadX + side * (near + a);
                if (a - lastLamp < 9 || !farmPlotCell(field, a, d) || farmPlotEdge(field, a, d)
                        || water.contains(ChunkPos.pack(x, z))) continue;
                city.setAtLevel(x, top + 1, z, Blocks.AIR.defaultBlockState());
                placeLowStreetLantern(city, x, z, top);
                lastLamp = a;
            }
        }
        if (crops >= 80 && !workSpots.isEmpty()) {
            BlockPos spot = workSpots.get(workSpots.size() / 2);
            city.setAtLevel(spot.getX() + 1, top + 1, spot.getZ(), Blocks.COMPOSTER.defaultBlockState());
            jobs.add(city.floor.offset(spot.above()));
            if (crops >= 185 && workSpots.size() > 7) {
                int variation = pathHash(city.floor.getX() + spot.getX(), city.floor.getZ() + spot.getZ(), 513);
                BlockPos feature = workSpots.get(variation % workSpots.size());
                if (variation < 72 && feature.distManhattan(spot) > 3) {
                    if (near == FARM_FIELD_EDGES[0]) {
                        city.setAtLevel(feature.getX(), top + 1, feature.getZ(), Blocks.SPRUCE_FENCE.defaultBlockState());
                        city.setAtLevel(feature.getX(), top + 2, feature.getZ(), Blocks.LANTERN.defaultBlockState());
                    } else if (near < FARM_FIELD_EDGES[2]) {
                        buildScarecrow(city, feature.getX(), top, feature.getZ(), side);
                    }
                }
            }
        }
    }

    private static boolean farmPlotCell(boolean[][] field, int a, int d) {
        return a >= 0 && a < field.length && d >= 0 && d < field[0].length && field[a][d];
    }

    private static boolean farmPlotEdge(boolean[][] field, int a, int d) {
        return !farmPlotCell(field, a - 1, d) || !farmPlotCell(field, a + 1, d)
                || !farmPlotCell(field, a, d - 1) || !farmPlotCell(field, a, d + 1);
    }

    private static boolean farmPlotIrrigation(java.util.Set<Long> water, int x, int z) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                if (water.contains(ChunkPos.pack(x + dx, z + dz))) return true;
            }
        }
        return false;
    }

    private static void buildScarecrow(Builder city, int x, int y, int z, int side) {
        city.setAtLevel(x, y + 1, z, Blocks.SPRUCE_FENCE.defaultBlockState());
        city.setAtLevel(x, y + 2, z, Blocks.HAY_BLOCK.defaultBlockState());
        for (int dx : new int[]{-1, 1}) {
            city.setAtLevel(x + dx, y + 2, z, Blocks.SPRUCE_FENCE.defaultBlockState());
        }
        city.setAtLevel(x, y + 3, z, Blocks.CARVED_PUMPKIN.defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, side < 0 ? Direction.EAST : Direction.WEST));
    }

    private static void buildApproachRoad(Builder city, int gate, int direction) {
        int height = city.gradedStreets() ? city.gateGround(gate) : city.sampleGround(-12, 12, gate - 6, gate + 6);
        int end = city.gradedStreets() ? city.approachLanding(gate).distance()
                : city.terrain.extent() - Math.abs(gate) - 3;
        List<BlockPos> lampStops = new ArrayList<>();
        for (int distance = 11; distance <= end; distance++) {
            int z = gate + direction * distance;
            int x = city.gradedStreets() ? city.approachCenter(gate, z) : farmRoadX(direction, distance);
            if (city.gradedStreets()) {
                Integer pavement = city.pavedGrounds.get(ChunkPos.pack(x, z));
                int interval = city.landscaped() ? 12 : 24;
                if (pavement != null && (distance % interval == 0 || city.terrain.contourStreets() && distance == end - 3)) {
                    lampStops.add(new BlockPos(x, pavement, z));
                }
                if (pavement != null && city.terrain.finishedRoads() && distance > checkpointDistance(city.terrain) + 12) {
                    decorateOuterRoad(city, x, z, pavement, distance);
                }
                continue;
            }
            height = city.pavedGrounds.getOrDefault(ChunkPos.pack(x, z), height + Integer.signum(
                    city.groundAt(x, z) + (city.waterDepth(x, z) > 0 ? 1 : 0) - height));
            for (int dx = -2; dx <= 2; dx++) {
                int px = x + dx;
                if (!city.canDecorateGap(px, z)) continue;
                if (Math.abs(dx) == 2 && distance > 15 && pathHash(px, z, 159) < 15) continue;
                BlockState surface = city.waterDepth(px, z) > 0 ? Blocks.SPRUCE_PLANKS.defaultBlockState()
                        : pathHash(px, z, 178) < 25 ? Blocks.COARSE_DIRT.defaultBlockState()
                        : Blocks.DIRT_PATH.defaultBlockState();
                city.earthwork(px, z, height, 3, surface);
                city.markPaved(px, z, height);
            }
            if (distance > 20 && distance % 18 == 0) {
                lampStops.add(new BlockPos(x, height, z));
            }
        }
        if (city.gradedStreets() && city.terrain.finishedRoads() && !city.terrain.sixRings()) {
            List<BlockPos> outer = new ArrayList<>();
            for (int distance = checkpointDistance(city.terrain) + 18; distance <= end - 4; distance += 10) {
                int z = gate + direction * distance;
                BlockPos post = city.pavedPost(city.approachCenter(gate, z), z, 0);
                if (post != null) outer.add(post);
            }
            if (outer.size() > 1) {
                for (int i = outer.size() - 2; i > 0; i--) outer.add(outer.get(i));
                city.setter.npcRoute("link_patrol:" + (direction < 0 ? "north" : "south"), outer);
            }
        }
        for (int index = 0; index < lampStops.size(); index++) {
            BlockPos stop = lampStops.get(index);
            Direction side = index % 2 == 0 ? Direction.WEST : Direction.EAST;
            if (city.terrain.openCity() && Math.abs(stop.getZ() - gate) > end - 4) continue;
            boolean showcase = index % 4 == 0 && (!city.terrain.openCity()
                    || Math.abs(stop.getZ() - gate) < outerBorderDistance(city.terrain) - 10);
            if (!placeApproachStreetLantern(city, stop, side, showcase)) {
                placeApproachStreetLantern(city, stop, side.getOpposite(), false);
            }
        }
    }

    private static void decorateOuterRoad(Builder city, int x, int z, int y, int distance) {
        for (int side : new int[]{-1, 1}) {
            int shoulder = x + side * 6;
            int outside = x + side * 7;
            if (city.waterDepth(outside, z) > 0 && city.canDecorateGap(outside, z)) {
                if (Math.floorMod(distance + side * 3, 12) == 0) {
                    city.fillAtLevel(shoulder, city.groundAt(shoulder, z) - city.waterDepth(shoulder, z),
                            z, shoulder, y - 1, z, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                }
                if (Math.floorMod(distance + side * 3, 6) < 2
                        && city.pavedGrounds.getOrDefault(ChunkPos.pack(shoulder, z), Integer.MIN_VALUE) == y) {
                    // Paired railing segments outside the walking surface, on a real bridge edge.
                    city.setAtLevel(outside, y, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
                    city.setAtLevel(outside, y + 1, z, Blocks.SPRUCE_FENCE.defaultBlockState());
                    city.reserve(outside, outside, z, z);
                }
            } else if (!city.terrain.sixRings() && Math.floorMod(distance + side * 4, 12) == 6) {
                int px = x + side * 8;
                if (city.canDecorateGap(px, z) && city.waterDepth(px, z) == 0
                        && Math.abs(city.groundAt(px, z) - y) <= 3) {
                    int ground = city.groundAt(px, z);
                    city.earthwork(px, z, ground, 2, Blocks.MOSS_BLOCK.defaultBlockState());
                    city.setAtLevel(px, ground + 1, z, (pathHash(px, z, 910) < 48
                            ? Blocks.FLOWERING_AZALEA : Blocks.CORNFLOWER).defaultBlockState());
                    city.reserve(px, px, z, z);
                }
            }
        }
    }

    private static int farmRoadX(int direction, int distance) {
        return direction * (int) Math.round(7 * Math.sin((distance - 8) * 0.038)
                * Math.min(1.0, (distance - 8) / 30.0));
    }

    private static boolean placeApproachStreetLantern(Builder city, BlockPos road, Direction side, boolean showcase) {
        int start = city.landscaped() ? 7 : city.gradedStreets() ? 4 : 3;
        if (showcase) {
            int x = road.getX() + side.getStepX() * (start + 2);
            int z = road.getZ();
            int ground = city.groundAt(x, z);
            if (Math.abs(ground - road.getY()) <= 2 && (city.landscaped()
                    ? placeStreetDetail(city, LANTERN_ARM, x, z, ground, side.getOpposite())
                    : placeStreetLantern(city, x, z, side.getOpposite()))) return true;
        }
        for (int dz : new int[]{0, -1, 1, -2, 2, -3, 3}) {
            for (int offset = start; offset <= start + 3; offset++) {
                int x = road.getX() + side.getStepX() * offset;
                int z = road.getZ() + dz;
                if (!city.canDecorateGap(x, z) || Math.abs(city.groundAt(x, z) - road.getY()) > 7
                        || city.terrain.finishedRoads() && city.waterDepth(x, z) > 0
                                && road.getY() < city.groundAt(x, z)) continue;
                if (city.terrain.finishedRoads()) city.earthwork(x, z, road.getY(), 3, Blocks.STONE_BRICKS.defaultBlockState());
                else city.gradeSurface(x, z, road.getY(), 3, Blocks.STONE_BRICKS.defaultBlockState());
                placeLowStreetLantern(city, x, z, road.getY());
                return true;
            }
        }
        return false;
    }

    private static boolean placeFarmBuilding(Builder city, String name, int gate, int direction, int side,
                                             int x, int distance, Direction towardRoad) {
        return placeFarmBuilding(city, name, gate, direction, side, x, distance, towardRoad, null);
    }

    private static boolean placeFarmBuilding(Builder city, String name, int gate, int direction, int side,
                                             int x, int distance, Direction towardRoad, String role) {
        Direction front = city.terrain.civicCrossroads() ? roadDistrictFront(city, name) : switch (name) {
            case "farm_windmill_2" -> Direction.NORTH;
            case "farm_windmill_3" -> city.terrain.finishedRoads() ? Direction.EAST : Direction.SOUTH;
            case "farm_cottage_2" -> Direction.WEST;
            case "medieval_field_cottage" -> Direction.EAST;
            default -> Direction.SOUTH;
        };
        Rotation rotation = rotationBetween(front, towardRoad);
        // New hamlets already have nearby lanes. Bound failed placements on mountain and water edges.
        boolean local = city.terrain.openCity();
        int[] lateral = local ? new int[]{0, 12, -9} : new int[]{0, 12, -9, 24, 36};
        int[] lengthwise = local ? new int[]{0, 9, -9} : new int[]{0, 10, -12, 20, -22};
        for (int dx : lateral) {
            for (int dz : lengthwise) {
                int cx = side * (x + dx);
                int cz = gate + direction * (distance + dz);
                var lot = new DistrictLot(name, cx, cz, rotation, role);
                if (city.terrain.ruralSettlements() && role != null && role.startsWith("rural_home:")) {
                    Identifier id = templateId("imported/" + name);
                    Vec3i size = city.templatePlacer.size(id);
                    if (size == null) return false;
                    if (placeDistrictLotAt(city, lot, true, id, size, cx, cz, rotation)) return true;
                    Rotation opposite = rotationBetween(front, towardRoad.getOpposite());
                    if (placeDistrictLotAt(city, lot, true, id, size, cx, cz, opposite)) return true;
                } else if (local) {
                    Identifier id = templateId("imported/" + name);
                    Vec3i size = city.templatePlacer.size(id);
                    if (size == null) return false;
                    if (placeDistrictLotAt(city, lot, true, id, size, cx, cz, rotation)) return true;
                } else if (placeDistrictLot(city, lot, true)) return true;
            }
        }
        return false;
    }

    private static Rotation rotationBetween(Direction from, Direction to) {
        for (Rotation rotation : Rotation.values()) {
            if (rotation.rotate(from) == to) return rotation;
        }
        throw new IllegalArgumentException("Expected horizontal directions");
    }

    private static void buildApproachField(Builder city, int x, int z, int side, int index, RandomSource random) {
        for (int halfWidth : new int[]{11 + random.nextInt(3), 8, 6}) {
            int halfDepth = halfWidth - 2;
            for (int dx : new int[]{0, 12, -10, 24, 36, 49}) {
                for (int dz : new int[]{0, -9, 9, -17, 17}) {
                    int cx = x + dx * side;
                    int cz = z + dz;
                    int x1 = cx - halfWidth;
                    int x2 = cx + halfWidth;
                    int z1 = cz - halfDepth;
                    int z2 = cz + halfDepth;
                    int top = city.sampleGround(x1, x2, z1, z2);
                    if (!city.farmSite(x1, x2, z1, z2, top, 5)) continue;
                    plantWheatField(city, x1, x2, z1, z2, top, cx, cz, side, index);
                    return;
                }
            }
        }
    }

    private static void plantWheatField(Builder city, int x1, int x2, int z1, int z2,
                                        int top, int cx, int cz, int side, int index) {
        BlockState tilled = Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE);
        int zAccess = cz + Math.floorMod(index, 3) - 1;
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                int edgeX = Math.min(x - x1, x2 - x);
                int edgeZ = Math.min(z - z1, z2 - z);
                if (edgeX + edgeZ < 3 || edgeX < 2 && edgeZ < 6 && pathHash(x, z, 318) < 28) continue;
                boolean track = z == zAccess;
                boolean border = edgeX == 0 || edgeZ == 0;
                boolean canal = Math.floorMod(x - x1 - 3, 7) == 0 || x == x2 - 2;
                int hash = pathHash(x, z, 317);
                boolean wetCell = canal && edgeX >= 2 && edgeZ >= 3 && Math.abs(z - zAccess) >= 2;
                boolean bank = Math.abs(z - zAccess) == 1 && canal || edgeZ == 2 && canal
                        || edgeZ >= 3 && Math.abs(z - zAccess) >= 2
                        && (Math.floorMod(x - x1 - 4, 7) == 0 || Math.floorMod(x - x1 - 2, 7) == 0
                                || x == x2 - 3 || x == x2 - 1);
                BlockState soil = track ? Blocks.COARSE_DIRT.defaultBlockState()
                        : border ? Blocks.GRASS_BLOCK.defaultBlockState()
                        : wetCell ? Blocks.WATER.defaultBlockState() : bank ? Blocks.MUD_BRICKS.defaultBlockState() : tilled;
                city.farmSurface(x, z, top, soil);
                if (soil == tilled) {
                    int age = hash < 8 ? 3 + hash % 3 : CropBlock.MAX_AGE;
                    city.setAtLevel(x, top + 1, z, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, age));
                }
            }
        }
        city.reserve(x1, x2, z1, z2);
        int postX = cx;
        // Keep the farmer and its workstation in the same chunk, even at a chunk boundary.
        if (Math.floorMod(city.floor.getX() + postX, 16) == 15) postX--;
        city.setAtLevel(postX + 1, top + 1, zAccess, Blocks.COMPOSTER.defaultBlockState());
        city.setter.npcPost("farmer:" + index, city.floor.offset(postX, top + 1, zAccess));
        int entrance = side < 0 ? x2 + 1 : x1 - 1;
        city.connectToRoad(entrance, zAccess, 72, top);
        placeFarmLantern(city, entrance, top, zAccess, Direction.SOUTH);
    }

    private static void placeFarmLantern(Builder city, int x, int y, int z, Direction offset) {
        int lx = x + 3 * offset.getStepX();
        int lz = z + 3 * offset.getStepZ();
        if (!city.canDecorateGap(lx, lz) || city.waterDepth(lx, lz) > 0
                || Math.abs(city.groundAt(lx, lz) - y) > 3) return;
        y = city.groundAt(lx, lz);
        city.earthwork(lx, lz, y, 3, Blocks.COARSE_DIRT.defaultBlockState());
        city.setAtLevel(lx, y + 1, lz, Blocks.SPRUCE_FENCE.defaultBlockState());
        city.setAtLevel(lx, y + 2, lz, Blocks.LANTERN.defaultBlockState());
        city.reserve(lx, lx, lz, lz);
    }

    private static boolean placeStreetLantern(Builder city, int x, int z, Direction road) {
        Vec3i size = city.templatePlacer.size(CHINESE_STREET_LANTERN);
        if (size == null) return false;
        boolean turn = road.getAxis() == Direction.Axis.Z;
        Rotation rotation = turn ? Rotation.CLOCKWISE_90 : Rotation.NONE;
        int halfWidth = (turn ? size.getZ() : size.getX()) / 2;
        int halfDepth = (turn ? size.getX() : size.getZ()) / 2;
        int x1 = x - halfWidth;
        int x2 = x + halfWidth;
        int z1 = z - halfDepth;
        int z2 = z + halfDepth;
        int ground = city.groundAt(x, z);
        int extent = city.terrain.extent();
        if (x1 < -extent || x2 > extent || z1 < -extent || z2 > extent
                || city.waterDepth(x, z) > 0 || !city.canReserve(x1, x2, z1, z2)) {
            return false;
        }
        for (int px = x1; px <= x2; px++) {
            for (int pz = z1; pz <= z2; pz++) {
                if (city.groundAt(px, pz) > ground + 2) return false;
            }
        }
        city.earthwork(x, z, ground, size.getY(), Blocks.STONE_BRICKS.defaultBlockState());
        for (int px = x1; px <= x2; px++) {
            for (int pz = z1; pz <= z2; pz++) {
                city.setter.clearAbove(city.floor.getX() + px, city.floor.getY() + ground + 4,
                        city.floor.getZ() + pz);
            }
        }
        BlockPos origin = city.floor.offset(x1, ground + 1, z1);
        city.templatePlacer.place(CHINESE_STREET_LANTERN, origin, rotation, city.bounds,
                RandomSource.create(origin.asLong()));
        city.reserve(x1, x2, z1, z2);
        city.visibleStreetLamps.put(ChunkPos.pack(x, z), ground + 3);
        return true;
    }

    private static boolean placeStreetDetail(Builder city, Identifier id, int x, int z, int y, Direction facing) {
        Vec3i size = city.templatePlacer.size(id);
        if (size == null) return false;
        Rotation rotation = rotationBetween(Direction.SOUTH, facing);
        boolean turned = facing.getAxis() == Direction.Axis.X;
        int width = turned ? size.getZ() : size.getX();
        int depth = turned ? size.getX() : size.getZ();
        int x1 = x - width / 2;
        int z1 = z - depth / 2;
        int x2 = x1 + width - 1;
        int z2 = z1 + depth - 1;
        if (Math.abs(x) + 4 >= city.terrain.extent() || Math.abs(z) + 4 >= city.terrain.extent()
                || !city.canReserve(x1, x2, z1, z2) || city.waterDepth(x, z) > 0) return false;
        for (int px = x1; px <= x2; px++) for (int pz = z1; pz <= z2; pz++) {
            if (Math.abs(city.groundAt(px, pz) - y) > 2 || city.waterDepth(px, pz) > 0) return false;
        }
        for (int px = x1; px <= x2; px++) for (int pz = z1; pz <= z2; pz++) {
            city.earthwork(px, pz, y, 4, (id.equals(LANTERN_ARM) ? Blocks.PACKED_MUD : Blocks.MOSS_BLOCK).defaultBlockState());
        }
        BlockPos anchor = city.floor.offset(x1, y + 1, z1);
        city.templatePlacer.place(id, anchor, rotation, city.bounds, RandomSource.create(anchor.asLong()));
        city.reserve(x1, x2, z1, z2);
        if (id.equals(LANTERN_ARM)) city.visibleStreetLamps.put(ChunkPos.pack(x, z), y + 3);
        return true;
    }

    private static void placeLowStreetLantern(Builder city, int x, int z, int ground) {
        city.setAtLevel(x, ground, z, Blocks.STONE_BRICKS.defaultBlockState());
        city.setAtLevel(x, ground + 1, z, Blocks.STONE_BRICK_WALL.defaultBlockState());
        city.setAtLevel(x, ground + 2, z, Blocks.LANTERN.defaultBlockState());
        city.reserve(x, x, z, z);
        city.visibleStreetLamps.put(ChunkPos.pack(x, z), ground + 2);
    }

    private static void decorateRoadEdges(Builder city) {
        BlockState leaves = Blocks.CHERRY_LEAVES.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
        for (long road : city.streetWidths.keySet().stream().sorted().toList()) {
            int x = ChunkPos.getX(road), z = ChunkPos.getZ(road);
            int width = city.streetWidths.get(road);
            Integer y = city.pavedGrounds.get(road);
            if (y == null || insideCivicCourt(x, z)) continue;
            if (Math.abs(z - city.gate(z < 0)) <= 28 && Math.abs(x) <= 18) continue;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (!city.pavedGrounds.containsKey(ChunkPos.pack(x - side.getStepX(), z - side.getStepZ()))) continue;
                int px = x + side.getStepX(), pz = z + side.getStepZ();
                if (!freeRoadVerge(city, px, pz, y)) continue;
                Direction along = side.getClockWise();
                if (city.pavedGrounds.containsKey(ChunkPos.pack(px + along.getStepX(), pz + along.getStepZ()))
                        || city.pavedGrounds.containsKey(ChunkPos.pack(px - along.getStepX(), pz - along.getStepZ()))) continue;
                int row = along.getAxis() == Direction.Axis.X ? px : pz;
                boolean inTown = city.wallDistance(px, pz) < 0;
                if ((!city.terrain.livedInTown() || inTown) && Math.floorMod(row, width == 9 ? 17 : 9) < 2) continue;
                if (width >= 9) {
                    city.earthwork(px, pz, y, 2, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                    city.reserve(px, px, pz, pz);
                    px += side.getStepX();
                    pz += side.getStepZ();
                    if (!freeRoadVerge(city, px, pz, y)) continue;
                }
                city.earthwork(px, pz, y, 2, (inTown ? Blocks.GRASS_BLOCK : Blocks.COARSE_DIRT).defaultBlockState());
                if (city.terrain.livedInTown() && !inTown) {
                    city.setAtLevel(px, y + 1, pz, Blocks.SPRUCE_FENCE.defaultBlockState());
                    city.reserve(px, px, pz, pz);
                    if (Math.floorMod(row, width + 6) == 4) {
                        city.setAtLevel(px, y + 2, pz, Blocks.LANTERN.defaultBlockState());
                        city.visibleStreetLamps.put(ChunkPos.pack(px, pz), y + 2);
                    }
                } else if (Math.floorMod(row, width + 6) == 4) {
                    placeLowStreetLantern(city, px, pz, y);
                    if (width >= 9) {
                        city.setAtLevel(px, y + 2, pz, Blocks.STONE_BRICK_WALL.defaultBlockState());
                        city.setAtLevel(px, y + 3, pz, Blocks.LANTERN.defaultBlockState());
                    }
                } else {
                    BlockState trim = !inTown ? Blocks.SPRUCE_FENCE.defaultBlockState()
                            : width == 3 ? leaves
                            : (Math.floorMod(row, 5) == 0 ? Blocks.AZALEA : Blocks.PINK_PETALS).defaultBlockState();
                    city.setAtLevel(px, y + 1, pz, trim);
                    city.reserve(px, px, pz, pz);
                }
            }
        }
    }

    private static boolean freeRoadVerge(Builder city, int x, int z, int y) {
        return city.canDecorateGap(x, z) && city.waterDepth(x, z) == 0 && Math.abs(city.groundAt(x, z) - y) <= 3;
    }

    private static void landscapeTownStreets(Builder city, RandomSource random) {
        List<BlockPos> lamps = new ArrayList<>();
        List<BlockPos> tallLamps = new ArrayList<>();
        List<BlockPos> beds = new ArrayList<>();
        for (int z = city.gate(true) + 13; z < city.gate(false) - 12; z++) {
            for (int x = -city.terrain.extent(); x <= city.terrain.extent(); x++) {
                if (!city.insideDistrict(x, z, 4) || !city.canDecorateGap(x, z)) continue;
                int ground = city.groundAt(x, z);
                Direction road = city.pavedNeighbor(x, ground, z);
                if (road == null) continue;
                BlockPos here = new BlockPos(x, 0, z);
                if (isMarketSquareColumn(x, z) || isMarketSquareColumn(x + road.getStepX() * 2,
                        z + road.getStepZ() * 2)) continue;
                if (lamps.stream().noneMatch(lamp -> lamp.distSqr(here) < 10 * 10)) {
                    if (Math.abs(x) <= 39 && tallLamps.stream().noneMatch(lamp -> lamp.distSqr(here) < 31 * 31)
                            && placeStreetLantern(city, x, z, road)) {
                        tallLamps.add(here);
                    } else {
                        Integer curb = null;
                        for (int offset = 1; curb == null && offset <= 3; offset++) {
                            curb = city.pavedGrounds.get(ChunkPos.pack(x + road.getStepX() * offset,
                                    z + road.getStepZ() * offset));
                        }
                        if (curb == null) continue;
                        city.gradeSurface(x, z, curb, 2, Blocks.STONE_BRICKS.defaultBlockState());
                        placeLowStreetLantern(city, x, z, curb);
                    }
                    lamps.add(here);
                    continue;
                }
                if (pathHash(x, z, 807) < 42 && beds.stream().noneMatch(bed -> bed.distSqr(here) < 9 * 9)
                        && plantStreetBed(city, x, z, ground, road, random)) {
                    beds.add(here);
                }
            }
        }
    }

    private static void lightCivicAvenues(Builder city) {
        // Snap lamps to the curb at each grade; don't occupy the nine walking lanes.
        for (long key : city.streetWidths.keySet().stream().sorted().toList()) {
            if (city.streetWidths.get(key) != 9) continue;
            int x = ChunkPos.getX(key), z = ChunkPos.getZ(key);
            Integer y = city.pavedGrounds.get(key);
            if (y == null || !city.insideDistrict(x, z, 4) || hasVisibleLampNear(city, x, z, y, 11)) continue;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                int px = x + side.getStepX(), pz = z + side.getStepZ();
                if (!city.pavedGrounds.containsKey(ChunkPos.pack(x - side.getStepX(), z - side.getStepZ()))
                        || !freeRoadVerge(city, px, pz, y) || hasVisibleLampNear(city, px, pz, y, 9)) continue;
                city.earthwork(px, pz, y, 4, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                placeLowStreetLantern(city, px, pz, y);
                city.setAtLevel(px, y + 2, pz, Blocks.STONE_BRICK_WALL.defaultBlockState());
                city.setAtLevel(px, y + 3, pz, Blocks.LANTERN.defaultBlockState());
                city.visibleStreetLamps.put(ChunkPos.pack(px, pz), y + 3);
                break;
            }
        }
    }

    private static void fillStreetLightGaps(Builder city) {
        Set<Long> visited = new HashSet<>();
        // Visit a road cell once per small tile, without walking into building or crop footprints.
        for (var entry : city.pavedGrounds.entrySet()) {
            int x = ChunkPos.getX(entry.getKey());
            int z = ChunkPos.getZ(entry.getKey());
            int y = entry.getValue();
            long tile = ChunkPos.pack(Math.floorDiv(x, 5), Math.floorDiv(z, 5));
            if (!city.canPaintRoad(x, x, z, z) || isMarketSquareColumn(x, z) || !visited.add(tile)
                    || hasVisibleLampNear(city, x, z, y, 8)) continue;
            for (int distance = 1; distance <= 8; distance++) {
                boolean placed = false;
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    int px = x + distance * side.getStepX();
                    int pz = z + distance * side.getStepZ();
                    if (!city.canDecorateGap(px, pz) || Math.abs(px) > city.terrain.extent()
                            || Math.abs(pz) > city.terrain.extent() || city.waterDepth(px, pz) > 0
                            || Math.abs(city.groundAt(px, pz) - y) > 4
                            || hasVisibleLampNear(city, px, pz, y, 6)) continue;
                    city.earthwork(px, pz, y, 3, Blocks.STONE_BRICKS.defaultBlockState());
                    placeLowStreetLantern(city, px, pz, y);
                    placed = true;
                    break;
                }
                if (placed) break;
            }
        }
    }

    private static boolean hasVisibleLampNear(Builder city, int x, int z, int ground, int reach) {
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach + Math.abs(dx); dz <= reach - Math.abs(dx); dz++) {
                Integer height = city.visibleStreetLamps.get(ChunkPos.pack(x + dx, z + dz));
                if (height != null && Math.abs(height - ground - 1) <= 4) return true;
            }
        }
        return false;
    }

    private static void lightPavedWays(Builder city) {
        // Schedule at most two fallback spots per 5x5 tile at each grade. If a column
        // is obstructed, a lamp on another column can still light the walkway.
        Map<Long, Integer> cells = new HashMap<>();
        int tileSize = city.terrain.finishedRoads() ? 5 : 6;
        int candidates = city.terrain.finishedRoads() ? 2 : 1;
        for (var entry : city.pavedGrounds.entrySet()) {
            int x = ChunkPos.getX(entry.getKey());
            int z = ChunkPos.getZ(entry.getKey());
            int ground = entry.getValue();
            long cell = BlockPos.asLong(Math.floorDiv(x, tileSize), city.terrain.finishedRoads() ? ground : 0,
                    Math.floorDiv(z, tileSize));
            if (city.canPaintRoad(x, x, z, z) && cells.getOrDefault(cell, 0) < candidates) {
                cells.merge(cell, 1, Integer::sum);
                city.setter.lightIfOpen(city.floor.offset(x, ground + 1, z));
            }
        }
    }

    private static boolean plantStreetBed(Builder city, int x, int z, int ground, Direction road,
                                          RandomSource random) {
        Direction along = road.getClockWise();
        int treeX = x - 2 * road.getStepX();
        int treeZ = z - 2 * road.getStepZ();
        boolean tree = true;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int px = treeX + dx;
                int pz = treeZ + dz;
                if (Math.abs(dx) + Math.abs(dz) > 3) continue;
                if (!city.canDecorateGap(px, pz) || city.pavedGrounds.containsKey(ChunkPos.pack(px, pz))
                        || city.waterDepth(px, pz) > 0 || Math.abs(city.groundAt(px, pz) - ground) > 2) tree = false;
            }
        }
        for (int i = -1; i <= 1; i++) {
            int px = x + along.getStepX() * i;
            int pz = z + along.getStepZ() * i;
            if (!city.canDecorateGap(px, pz) || city.waterDepth(px, pz) > 0
                    || Math.abs(city.groundAt(px, pz) - ground) > 1) return false;
        }
        if (tree) {
            city.earthwork(treeX, treeZ, ground, 3, Blocks.GRASS_BLOCK.defaultBlockState());
            buildSmallTree(city, treeX, treeZ, ground, random.nextInt(5) != 0);
            city.reserve(treeX - 2, treeX + 2, treeZ - 2, treeZ + 2);
        } else {
            if (city.terrain.wide() && placeStreetDetail(city, COTTAGE_FLOWER_BOX, x - road.getStepX(),
                    z - road.getStepZ(), ground, road)) return true;
            reserveStreetPlanter(city, x, z, ground);
        }
        // The greenery and the trim both stay on the garden side of the curb.
        for (int i : new int[]{-1, 1}) {
            int px = x + along.getStepX() * i;
            int pz = z + along.getStepZ() * i;
            city.earthwork(px, pz, ground, 2, Blocks.GRASS_BLOCK.defaultBlockState());
            city.setAtLevel(px, ground + 1, pz, (tree ? Blocks.PINK_PETALS : flower(random)).defaultBlockState());
            city.reserve(px, px, pz, pz);
        }
        return true;
    }

    private static void reserveStreetPlanter(Builder city, int x, int z, int ground) {
        city.earthwork(x, z, ground, 2, Blocks.MOSS_BLOCK.defaultBlockState());
        city.setAtLevel(x, ground + 1, z, Blocks.POTTED_OXEYE_DAISY.defaultBlockState());
        city.reserve(x, x, z, z);
    }

    private static void buildDistrictOutskirts(Builder city, RandomSource random) {
        for (int direction : new int[]{-1, 1}) {
            int gate = city.gate(direction < 0);
            for (int side : new int[]{-1, 1}) {
                int startZ = gate + direction * 23;
                int bendX = side * (18 + random.nextInt(7));
                int bendZ = startZ + direction * (7 + random.nextInt(9));
                paintFarmLane(city, 0, startZ, bendX, bendZ);
                paintFarmLane(city, bendX, bendZ, side * 65, gate + direction * 45);
                for (int n = 0; n < 3; n++) {
                    buildOutlyingPlot(city, side * (20 + n * 17 + random.nextInt(7)),
                            gate + direction * (28 + random.nextInt(33)), random);
                }
            }
        }
        for (Frontage frontage : city.frontages) {
            if (Math.abs(frontage.z()) > 180) {
                city.connectToRoad(frontage.x(), frontage.z(), 72, frontage.y());
            }
        }
    }

    private static void buildOutskirts(Builder city, RandomSource random) {
        for (int direction : new int[]{-1, 1}) {
            int access = direction < 0 ? -125 : 128;
            for (int side : new int[]{-1, 1}) {
                int joinX = 0;
                int joinZ = access;
                for (int site = 0; site < 3; site++) {
                    int x = side * (28 + site * 30 + random.nextInt(15));
                    int z = direction * (122 + random.nextInt(39));
                    int setback = city.wallDistance(x, z) < 16 ? 14 : 10;
                    int houseZ = z + direction * setback;
                    if (!city.buildableLot(x - 10, x + 10, houseZ - 10, houseZ + 10,
                            city.groundAt(x, houseZ)) || city.waterDepth(x, z) > 1) {
                        continue;
                    }
                    Direction facing = direction < 0 ? Direction.SOUTH : Direction.NORTH;
                    Identifier house = HOUSE_TEMPLATE_IDS.get(random.nextBoolean() ? 9 : 0);
                    if (!placeTemplateBuilding(city, house, x, houseZ, facing, random, 19)) {
                        continue;
                    }
                    paintFarmLane(city, joinX, joinZ, x, z);
                    city.connectToRoad(city.frontages.getLast().x(), city.frontages.getLast().z(),
                            23, city.frontages.getLast().y());
                    joinX = x;
                    joinZ = z;
                    int plotX = x + side * (10 + random.nextInt(6));
                    int plotZ = z + direction * (2 + random.nextInt(8));
                    buildOutlyingPlot(city, plotX, plotZ, random);
                }
            }
        }
    }

    private static void paintFarmLane(Builder city, int x1, int z1, int x2, int z2) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(z2 - z1));
        for (int step = 0; step <= steps; step++) {
            double t = step / (double) Math.max(1, steps);
            double bend = Math.sin(Math.PI * t) * 6;
            int x = (int) Math.round(x1 + (x2 - x1) * t);
            int z = (int) Math.round(z1 + (z2 - z1) * t + Math.copySign(bend, z2));
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int px = x + dx;
                    int pz = z + dz;
                    int hash = pathHash(px, pz, 316);
                    if (!city.canDecorateGap(px, pz) || city.waterDepth(px, pz) > 2
                            || Math.abs(dx) + Math.abs(dz) > 1 && hash < 55) {
                        continue;
                    }
                    int y = city.groundAt(px, pz);
                    city.earthwork(px, pz, y, 3, hash < 22
                            ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.DIRT_PATH.defaultBlockState());
                    city.markPaved(px, pz, y);
                }
            }
        }
    }

    private static void buildOutlyingPlot(Builder city, int x, int z, RandomSource random) {
        if (!city.canReserve(x - 4, x + 4, z - 4, z + 4)
                || !city.buildableLot(x - 4, x + 4, z - 4, z + 4, city.groundAt(x, z))) {
            return;
        }
        city.useGroundAt(x - 3, x + 3, z - 3, z + 3);
        if (random.nextBoolean()) {
            buildVegetableGarden(city, x, z);
            for (int i = 0; i < 3; i++) {
                city.setGround(x + 3, 1 + i, z, Blocks.HAY_BLOCK.defaultBlockState());
            }
        } else {
            for (int dx : new int[]{-2, 2}) {
                for (int dz : new int[]{-2, 2}) {
                    city.fill(x + dx, x + dx, 0, 3, z + dz, z + dz, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                }
            }
            city.fill(x - 3, x + 3, 4, 4, z - 3, z + 3, Blocks.SPRUCE_SLAB.defaultBlockState());
            city.set(x - 1, 1, z, Blocks.BARREL.defaultBlockState());
            city.set(x + 1, 1, z, Blocks.COMPOSTER.defaultBlockState());
        }
        city.reserve(x - 4, x + 4, z - 4, z + 4);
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
        for (Direction side : Direction.Plane.HORIZONTAL) {
            city.setGround(cx + side.getStepX(), 1, cz + side.getStepZ(), Blocks.MUD_BRICKS.defaultBlockState());
        }
        city.setGround(cx, 1, cz, Blocks.WATER.defaultBlockState());
    }

    private static void buildSmallTree(Builder city, int cx, int cz, boolean cherry) {
        buildSmallTree(city, cx, cz, city.planned ? city.groundAt(cx, cz) : city.elevation, cherry);
    }

    private static void buildSmallTree(Builder city, int cx, int cz, int ground, boolean cherry) {
        if (cherry) {
            buildCherryTree(city, cx, cz, ground);
            return;
        }
        Block trunk = Blocks.OAK_LOG;
        city.fillAtLevel(cx, ground + 1, cz, cx, ground + 4, cz, trunk.defaultBlockState());
        Block leaves = Blocks.OAK_LEAVES;
        BlockState canopy = leaves.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                int distance = Math.abs(x) + Math.abs(z);
                if (distance <= 3) {
                    if (distance != 0) city.setAtLevel(cx + x, ground + 4, cz + z, canopy);
                    city.setAtLevel(cx + x, ground + 5, cz + z, canopy);
                }
            }
        }
        city.setAtLevel(cx, ground + 6, cz, canopy);
    }

    private static void buildCherryTree(Builder city, int cx, int cz, int ground) {
        RandomSource shape = RandomSource.create(city.floor.offset(cx, ground, cz).asLong() ^ 0xC4E22910L);
        int height = 4 + shape.nextInt(3);
        Direction lean = Direction.from2DDataValue(shape.nextInt(4));
        int bx = lean.getStepX();
        int bz = lean.getStepZ();
        BlockState leaves = Blocks.CHERRY_LEAVES.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
        for (int layer = -1; layer <= 2; layer++) {
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                int radius = layer == 2 ? 1 : layer == -1 ? 2 : 3;
                int distance = Math.abs(dx - bx) + Math.abs(dz - bz);
                boolean tuft = layer <= 0 && Math.abs(dx + bx) + Math.abs(dz + bz) <= 1;
                if (tuft || distance < radius || distance == radius && shape.nextBoolean()) {
                    city.setAtLevel(cx + dx, ground + height + layer, cz + dz, leaves);
                }
            }
        }
        BlockState log = Blocks.CHERRY_LOG.defaultBlockState();
        city.fillAtLevel(cx, ground + 1, cz, cx, ground + height - 1, cz, log);
        city.setAtLevel(cx + bx, ground + height - 1, cz + bz,
                log.setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, lean.getAxis()));
        city.setAtLevel(cx + bx, ground + height, cz + bz, log);
        if (shape.nextBoolean()) city.setAtLevel(cx - bx, ground + height - 2, cz - bz,
                log.setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, lean.getAxis()));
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
            chest.setChanged();
        }

    }

    static List<PopulationTask> populationTasks(BlockPos floor, MarketTownHeightGrid terrain, Map<String, BlockPos> posts) {
        return populationTasks(floor, terrain, posts, Map.of());
    }

    static List<PopulationTask> populationTasks(BlockPos floor, MarketTownHeightGrid terrain,
                                                 Map<String, BlockPos> posts, Map<String, List<BlockPos>> routes) {
        return populationTasks(floor, terrain, posts, routes, false);
    }

    static List<PopulationTask> populationTasks(BlockPos floor, MarketTownHeightGrid terrain,
                                                 Map<String, BlockPos> posts, Map<String, List<BlockPos>> routes,
                                                 boolean friendResidents) {
        boolean compact = terrain != null;
        List<PopulationTask> tasks = new ArrayList<>();
        tasks.add(new PopulationTask(
                PopulationKind.VENDOR,
                posts.getOrDefault("vendor", floor.offset(0, 1, compact ? 13 : 18)),
                "",
                0,
                "",
                MarketVendor.TOWN_POST_TAG
        ));
        boolean expanded = terrain != null && terrain.expanded();
        boolean graded = terrain != null && terrain.gradedStreets();
        boolean landscaped = terrain != null && terrain.landscaped();
        if (graded) {
            for (int index = 0; index < MARKET_PAVILIONS.length * PAVILION_STALLS.length * 2; index++) {
                BlockPos post = posts.get("stall:" + index);
                if (post != null) {
                    String name = landscaped ? TownHouseholds.streetName(floor, index + 500) : "910 摊主";
                    tasks.add(new PopulationTask(PopulationKind.STALL, post, name, index, "",
                            "townmarket910_population_stall_" + (index + 1)));
                }
            }
            for (int index = 0; index < MARKET_PAVILIONS.length * 2; index++) {
                BlockPos post = posts.get("market_visitor:" + index);
                if (post != null) {
                    tasks.add(new PopulationTask(PopulationKind.FAMILY, post,
                            landscaped ? TownHouseholds.streetName(floor, index + 400) : MALE_NAMES.get(index + 3) + " · 赶集人",
                            landscaped ? TownHouseholds.streetVariant(index) : index, "",
                            "townmarket910_population_market_visitor_" + (index + 1)));
                }
            }
        } else {
            int marketY = expanded ? sampledGround(terrain, -24, 24, 34, 74) + 1 : 1;
            int[][] stalls = compact ? TOWN_STALLS : STALL_CENTERS;
            for (int index = 0; index < stalls.length; index++) {
                int[] stall = stalls[index];
                tasks.add(new PopulationTask(PopulationKind.STALL,
                        floor.offset(stall[0] + (compact ? -Integer.signum(stall[0]) * 2 : 0), marketY, stall[1] + 2),
                        "910 摊主", index, "", "townmarket910_population_stall_" + (index + 1)));
            }
        }
        int[][] memberOffsets = {
                {-3, 2}, {3, 2}, {0, 4}, {0, 6}
        };
        int[] familyVariants = {0, 5, 7, 4};
        int[][] homes = compact ? TOWN_HOMES : HOUSE_CENTERS;
        int familyCount = expanded ? CITY_HOUSEHOLDS : homes.length;
        if (landscaped) {
            addTownHouseholds(tasks, floor, posts);
            if (terrain.adaptiveLayout()) addAdaptiveDistrictPopulation(tasks, floor, posts, routes);
        } else for (int family = 0; family < familyCount; family++) {
            int[] house = homes[family % homes.length];
            Direction facing = compact ? streetFacing(house) : HOUSE_FACINGS[family % HOUSE_FACINGS.length];
            BlockPos front = expanded ? posts.get("home:" + family)
                    : townFront(floor, house[0], house[1], facing, compact ? 6 : 15);
            if (front == null) {
                continue;
            }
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
        if (compact) {
            specialPositions = new BlockPos[]{
                    floor.offset(57, 1, -7), floor.offset(-54, 1, -1),
                    floor.offset(60, 1, 63), floor.offset(58, 1, -61),
                    floor.offset(-52, 1, -79), floor.offset(4, 3, 12),
                    floor.offset(-17, 1, 87), floor.offset(20, 1, 88),
                    floor.offset(-10, 1, TOWN_NORTH_GATE + 9), floor.offset(6, 1, 13)
            };
            specialRoles[8] = "gatekeeper";
            if (expanded) {
                for (int index = 0; index < specialPositions.length; index++) {
                    if (index == 8) {
                        specialPositions[index] = posts.getOrDefault("gatekeeper",
                                terrainPost(terrain, -10, landscapeGate(terrain, true) + 10));
                    } else {
                        specialPositions[index] = posts.getOrDefault(specialRoles[index],
                                terrainPost(terrain, index < 4 ? -10 - index * 2 : 10 + index, 76));
                    }
                }
            }
        }
        for (int index = 0; index < SPECIAL_NAMES.size(); index++) {
            if ((!friendResidents || compact) && terrain.repairLayout() && specialRoles[index].equals("clerk") && !terrain.workingNeighborhoods()) continue;
            if ((!friendResidents || compact) && terrain.adaptiveLayout() && specialRoles[index].equals("gatekeeper")) continue;
            if (landscaped && index != 8 && !posts.containsKey(specialRoles[index])) continue;
            tasks.add(new PopulationTask(
                    PopulationKind.SPECIAL,
                    specialPositions[index],
                    compact && index == 8 ? "城门值守 · 伊森"
                            : landscaped && index == 1 ? "酒馆老板娘 · 玛拉" : SPECIAL_NAMES.get(index),
                    specialVariants[index],
                    specialRoles[index],
                    "townmarket910_population_special_" + (index + 1)
            ));
        }
        if (landscaped) {
            if (terrain.chapterTwoLayout()) {
                addPostedResident(tasks, posts, "bridgekeeper", "木作师 · 方栎", 10, 31);
                addPostedResident(tasks, posts, "lamplighter", "灯匠 · 闻星", 13, 32);
            }
            addPostedResident(tasks, posts, "guildmaster", "公会会长 · 唐砚", 9, 11);
            addPostedResident(tasks, posts, "fisher", "渔夫 · 沈潮", 1, 12);
            if (compact && terrain.workingNeighborhoods()) {
                addPostedResident(tasks, posts, "airship", "空港值守 · 洛风", 12, 33);
            }
            String[] tavernNames = {"酒客 · 陆秋", "酒客 · 柳青", "醉倒的酒客 · 赵满"};
            for (int index = 0; index < tavernNames.length; index++) {
                BlockPos post = posts.get("tavern_guest:" + index);
                if (post != null) tasks.add(new PopulationTask(PopulationKind.SPECIAL, post,
                        tavernNames[index], index == 1 ? 5 : 0, index == 2 ? "tavern_asleep" : "tavern_drinker",
                        "townmarket910_population_tavern_" + (index + 1)));
            }
        }
        List<BlockPos> guardPositions = compact ? compactGuardPositions(floor, terrain, posts) : guardPositions(floor);
        List<String> roles = compact ? List.of("北门卫兵", "北门卫兵", "南门卫兵", "南门卫兵",
                "东街巡逻", "西街巡逻", "中央市场守卫", "中央市场守卫", "北郊巡逻", "南郊巡逻",
                "哨塔", "哨塔") : guardRoles();
        for (int index = 0; index < Math.min(guardPositions.size(), roles.size()); index++) {
            String postKey = "ground_guard:" + index;
            BlockPos post = posts.getOrDefault(postKey, guardPositions.get(index));
            String tag = "townmarket910_population_guard_" + (index + 1);
            List<BlockPos> route = routes.getOrDefault(postKey, List.of());
            if (landscaped && index >= 10) continue; // Authored tower entries below own these positions.
            if (landscaped && route.size() > 1) {
                addPatrolSquad(tasks, tag, roles.get(index), route);
            } else {
                tasks.add(new PopulationTask(PopulationKind.GUARD, post, "", 0, roles.get(index), tag, route));
            }
        }
        if (landscaped) posts.forEach((key, post) -> {
            if (terrain.livedInTown() && (key.startsWith("gate_guard:") || key.startsWith("harbor_gate_guard:"))) {
                String role = key.startsWith("harbor_") ? "港门卫兵" : key.startsWith("gate_guard:north:") ? "北门卫兵" : "南门卫兵";
                tasks.add(new PopulationTask(PopulationKind.GUARD, post, "", 0, role,
                        "townmarket910_population_" + key.replace(':', '_')));
            }
            if (terrain.terraceStreets() && key.startsWith("market_watch:")) {
                tasks.add(new PopulationTask(PopulationKind.GUARD, post, "", 0, "中央集市守卫",
                        "townmarket910_population_" + key.replace(':', '_')));
            }
            if (key.startsWith("sector_guard:")) {
                String[] sector = key.split(":");
                tasks.add(new PopulationTask(PopulationKind.GUARD, post, "", 0,
                        sector[1] + (sector[2].equals("-1") ? MarketGuard.BOW_SUFFIX : "近卫"),
                        "townmarket910_population_" + key.replace(':', '_')));
            }
            if (key.startsWith("gate_archer:") || key.startsWith("wall_archer:")) {
                tasks.add(new PopulationTask(PopulationKind.GUARD, post, "", 0, "哨塔",
                        "townmarket910_population_" + key.replace(':', '_')));
            }
            if (key.startsWith("civic_guard:")) tasks.add(new PopulationTask(PopulationKind.GUARD, post, "", 0,
                    terrain.adaptiveLayout() ? "卫兵" : "公共建筑岗", "townmarket910_population_" + key.replace(':', '_')));
        });
        if (expanded) {
            if (terrain.farmApproaches()) {
                if (terrain.landscaped()) {
                    addOuterGuardPosts(tasks, posts, routes);
                }
                int farmersPerGroup = terrain.wide() ? 7 : graded ? FARM_WORKERS_PER_GROUP : FIELDS_PER_GROUP;
                for (int index = 0; index < FARM_GROUPS * farmersPerGroup; index++) {
                    BlockPos farmer = posts.get("farmer:" + index);
                    if (farmer != null) {
                        String name = landscaped ? TownHouseholds.streetName(floor, index + 300) : "";
                        tasks.add(new PopulationTask(PopulationKind.FARMER, farmer, name, 0, "",
                                "townmarket910_population_farmer_" + (index + 1)));
                    }
                }
            }
            for (int index = 0; index < wallSectionCount(terrain); index++) {
                BlockPos tower = posts.get("tower:" + index);
                if (tower != null) {
                    String suffix = index == 2 ? "11" : index == 3 ? "12" : "tower_" + (index + 1);
                    tasks.add(new PopulationTask(PopulationKind.GUARD, tower, "", 0, "哨塔",
                            "townmarket910_population_guard_" + suffix));
                }
                List<BlockPos> route = routes.get("wall:" + index);
                if (route != null) {
                    String tag = "townmarket910_population_wall_" + (index + 1);
                    tasks.add(new PopulationTask(PopulationKind.GUARD, route.getFirst(), "", 0, WALL_PATROL, tag, route));
                    if (terrain.furnishedFrontages() && route.size() >= 7) {
                        List<BlockPos> rotated = new ArrayList<>(route);
                        java.util.Collections.rotate(rotated, -(route.size() / 4));
                        tasks.add(new PopulationTask(PopulationKind.GUARD, rotated.getFirst(), "", 0, WALL_PATROL,
                                tag + "_second", List.copyOf(rotated)));
                    }
                }
            }
        }
        if (landscaped) addNeighborhoodResidents(tasks, floor, posts);
        if (terrain != null && terrain.wide()) {
            posts.forEach((role, pos) -> {
                PopulationKind kind = role.startsWith("pasture:") || role.startsWith("apiary:") || role.startsWith("barn_cow:") ? PopulationKind.LIVESTOCK
                        : role.startsWith("garden_farmer:") ? PopulationKind.FARMER : null;
                if (kind != null) tasks.add(new PopulationTask(kind, pos, "", role.startsWith("apiary:") ? 2
                        : role.startsWith("pasture:") && Integer.parseInt(role.substring(8)) % 6 < 3 ? 0 : 1,
                        "", "townmarket910_population_" + role.replace(':', '_')));
            });
        }
        if (terrain != null && terrain.workingNeighborhoods()) {
            tasks.removeIf(task -> task.kind() == PopulationKind.FAMILY
                    && !task.tag().startsWith("townmarket910_population_market_visitor_")
                    || task.kind() == PopulationKind.FARMER || task.role().startsWith("tavern_"));
            for (int i = 0; i < 4; i++) {
                var post = posts.get("alley_stall:" + i);
                if (post != null) tasks.add(new PopulationTask(PopulationKind.STALL, post, "暗巷摊主 · 旧书匣", i,
                        "alley_stall", "townmarket910_population_stall_alley_" + i));
            }
            tasks.addAll(TownHouseholdPlan.plan(floor, posts));
            routes.entrySet().stream().filter(e -> e.getKey().startsWith("service_patrol:"))
                    .sorted(Map.Entry.comparingByKey()).forEach(e -> {
                        String tag = "townmarket910_population_" + e.getKey().replace(':', '_');
                        String[] squadRoles = {MarketGuard.CAPTAIN_SUFFIX, "近卫", MarketGuard.BOW_SUFFIX};
                        for (int j = 0; j < squadRoles.length; j++) tasks.add(new PopulationTask(PopulationKind.GUARD,
                                e.getValue().get(j), "", j, "镇务巡逻" + squadRoles[j],
                                j == 0 ? tag : tag + "_member_" + j, e.getValue()));
                    });
        }
        if (terrain != null && terrain.livedInTown()) {
            if (!terrain.workingNeighborhoods()) tasks.removeIf(task -> task.kind() != PopulationKind.GUARD && task.kind() != PopulationKind.VENDOR
                    && !(friendResidents && task.kind() == PopulationKind.SPECIAL
                    && !task.role().startsWith("tavern_")));
            if (terrain.terraceStreets()) routes.entrySet().stream()
                    .filter(entry -> entry.getKey().startsWith("terrace_lane:"))
                    .sorted(Map.Entry.comparingByKey()).limit(4).forEach(entry -> {
                        var line = entry.getValue();
                        var patrol = new ArrayList<BlockPos>();
                        for (int i = 2; i < line.size() - 1; i += 4) patrol.add(line.get(i));
                        for (int i = patrol.size() - 2; i > 0; i--) patrol.add(patrol.get(i));
                        if (patrol.size() >= 4) tasks.add(new PopulationTask(PopulationKind.GUARD,
                                patrol.getFirst(), "", 0, "街巷巡逻卫兵",
                                "townmarket910_population_" + entry.getKey().replace(':', '_'), List.copyOf(patrol)));
                    });
            // Unserved work plots remain as scenery, with the supporting quest code intact for older layouts.
        }
        tasks.sort(Comparator.comparingInt(task -> switch (task.kind()) {
            case GUARD -> 0;
            case VENDOR -> 1;
            case SPECIAL -> 2;
            case STALL, EXCHANGE_WORKER -> 3;
            case FARMER -> 4;
            case FAMILY -> 5;
            case LIVESTOCK -> 6;
        }));
        return tasks;
    }

    private static void addPostedResident(List<PopulationTask> tasks, Map<String, BlockPos> posts,
                                          String role, String name, int variant, int index) {
        BlockPos post = posts.get(role);
        if (post != null) {
            tasks.add(new PopulationTask(PopulationKind.SPECIAL, post, name, variant, role,
                    "townmarket910_population_special_" + index));
        }
    }

    private static void addAdaptiveDistrictPopulation(List<PopulationTask> tasks, BlockPos floor,
                                                        Map<String, BlockPos> posts, Map<String, List<BlockPos>> routes) {
        posts.entrySet().stream().filter(entry -> entry.getKey().startsWith("district_home:") || entry.getKey().startsWith("farm_home:")).sorted(Map.Entry.comparingByKey())
                .forEach(entry -> {
                    int family = (entry.getKey().startsWith("farm_home:") ? 250 : 100)
                            + Integer.parseInt(entry.getKey().substring(entry.getKey().indexOf(':') + 1));
                    tasks.add(new PopulationTask(PopulationKind.FAMILY, entry.getValue(),
                            TownHouseholds.familyName(floor, family, 0), TownHouseholds.familyVariant(family, 0),
                            "", TownHouseholds.tag(family, 0)));
                });
        posts.entrySet().stream().filter(entry -> entry.getKey().startsWith("exchange_worker:")).sorted(Map.Entry.comparingByKey())
                .forEach(entry -> {
                    String booth = entry.getKey().substring("exchange_worker:".length());
                    BlockPos job = posts.get("exchange_job:" + booth);
                    if (job != null) tasks.add(new PopulationTask(PopulationKind.EXCHANGE_WORKER, entry.getValue(),
                            "", 0, "", "townmarket910_population_exchange_" + booth.replace(':', '_'), List.of(job)));
                });
        routes.entrySet().stream().filter(entry -> entry.getKey().startsWith("city_patrol:")).sorted(Map.Entry.comparingByKey())
                .forEach(entry -> {
                    var route = entry.getValue();
                    String tag = "townmarket910_population_" + entry.getKey().replace(':', '_');
                    String[] roles = {MarketGuard.CAPTAIN_SUFFIX, "近卫", MarketGuard.BOW_SUFFIX};
                    for (int i = 0; i < roles.length; i++) {
                        // Spawn on surveyed pavement, not a geometric formation off the road edge.
                        var patrol = new ArrayList<BlockPos>(route.size());
                        for (int step = 0; step < route.size(); step++) {
                            patrol.add(route.get((step + i) % route.size()));
                        }
                        tasks.add(new PopulationTask(PopulationKind.GUARD, patrol.getFirst(), "", i,
                                "城内巡逻" + roles[i], tag + "_" + i, List.copyOf(patrol)));
                    }
                });
        routes.entrySet().stream().filter(entry -> entry.getKey().startsWith("district_patrol:")).sorted(Map.Entry.comparingByKey())
                .forEach(entry -> addPatrolSquad(tasks, "townmarket910_population_" + entry.getKey().replace(':', '_'),
                        "街区巡逻", entry.getValue()));
    }

    private static void addTownHouseholds(List<PopulationTask> tasks, BlockPos floor, Map<String, BlockPos> posts) {
        for (int family = 0; family < CITY_HOUSEHOLDS + 2 * FARM_GROUPS + 18; family++) {
            for (int member = 0; member < TownHouseholds.size(family); member++) {
                BlockPos post = posts.get("home:" + family + ":" + member);
                if (post == null) continue;
                tasks.add(new PopulationTask(PopulationKind.FAMILY, post,
                        TownHouseholds.familyName(floor, family, member), TownHouseholds.familyVariant(family, member),
                        "", TownHouseholds.tag(family, member)));
            }
        }
    }

    private static void addNeighborhoodResidents(List<PopulationTask> tasks, BlockPos floor, Map<String, BlockPos> posts) {
        List<Integer> slots = new ArrayList<>();
        for (int index = 0; index < NEIGHBORHOOD_COLUMNS * NEIGHBORHOOD_COLUMNS; index++) {
            if (posts.containsKey("neighbor:" + index)) slots.add(index);
        }
        java.util.Collections.shuffle(slots, new java.util.Random(floor.asLong()));
        int count = Math.min(slots.size(), Math.max(36, TOWN_POPULATION_TARGET - tasks.size()));
        for (int order = 0; order < count; order++) {
            int index = slots.get(order);
            tasks.add(new PopulationTask(PopulationKind.FAMILY, posts.get("neighbor:" + index),
                    TownHouseholds.streetName(floor, index), TownHouseholds.streetVariant(index), "",
                    "townmarket910_population_neighbor_" + index));
        }
    }

    private static void addOuterGuardPosts(List<PopulationTask> tasks, Map<String, BlockPos> posts,
                                           Map<String, List<BlockPos>> routes) {
        addArchers(tasks, posts, "harbor_archer", "harbor_archer");
        for (String section : List.of("north", "south")) {
            BlockPos gate = posts.get("gate_registrar:" + section);
            if (gate != null) tasks.add(new PopulationTask(PopulationKind.GUARD, gate, "", 0,
                    MarketGuard.GATE_REGISTRAR, "townmarket910_population_gate_registrar_" + section));
            for (int side : new int[]{-1, 1}) {
                BlockPos guard = posts.get("checkpoint:" + section + ":" + side);
                boolean registrar = side == (section.equals("north") ? -1 : 1);
                List<BlockPos> registrarRoute = registrar ? routes.get("registrar:" + section) : null;
                String tag = "townmarket910_population_checkpoint_" + section + "_" + side;
                if (registrarRoute != null) {
                    tasks.add(new PopulationTask(PopulationKind.GUARD, registrarRoute.getFirst(), "", 0,
                            MarketGuard.REGISTRAR, tag, registrarRoute));
                } else if (guard != null) {
                    tasks.add(new PopulationTask(PopulationKind.GUARD, guard, "", 0,
                            registrar ? MarketGuard.REGISTRAR : "边境关卡", tag));
                }
                addArchers(tasks, posts, "checkpoint_archer:" + section + ":" + side,
                        "checkpoint_archer_" + section + "_" + side);
            }
            List<BlockPos> route = routes.get("outer_patrol:" + section);
            if (route != null) addPatrolSquad(tasks, "townmarket910_population_outer_patrol_" + section,
                    section.equals("north") ? "北境巡逻" : "南境巡逻", route);
            List<BlockPos> link = routes.get("link_patrol:" + section);
            if (link != null) addPatrolSquad(tasks, "townmarket910_population_link_patrol_" + section,
                    section.equals("north") ? "北联络路巡逻" : "南联络路巡逻", link);
        }
    }

    private static void addPatrolSquad(List<PopulationTask> tasks, String tag, String role, List<BlockPos> route) {
        String[] roles = {MarketGuard.CAPTAIN_SUFFIX, "近卫", "近卫", MarketGuard.BOW_SUFFIX, MarketGuard.BOW_SUFFIX};
        BlockPos head = route.getFirst();
        Direction along = Direction.getNearest(route.get(1).getX() - head.getX(), 0, route.get(1).getZ() - head.getZ(), Direction.SOUTH);
        Direction across = along.getClockWise();
        for (int i = 0; i < roles.length; i++) {
            BlockPos post = i == 0 ? head : head.relative(along.getOpposite(), (i + 1) / 2)
                    .relative(across, i % 2 == 1 ? 1 : -1);
            tasks.add(new PopulationTask(PopulationKind.GUARD, post, "", i, role + roles[i],
                    i == 0 ? tag : tag + "_member_" + i, route));
        }
    }

    private static void addArchers(List<PopulationTask> tasks, Map<String, BlockPos> posts, String role, String id) {
        for (int index = 1; index <= 3; index++) {
            String key = index == 1 ? role : role + ":" + index;
            BlockPos post = posts.get(key);
            if (post == null) continue;
            String suffix = index == 1 ? id : id + "_" + index;
            tasks.add(new PopulationTask(PopulationKind.GUARD, post, "", 0, "哨塔",
                    "townmarket910_population_" + suffix));
        }
    }

    private static List<BlockPos> compactGuardPositions(BlockPos floor, MarketTownHeightGrid terrain,
                                                        Map<String, BlockPos> posts) {
        if (terrain.expanded()) {
            int north = landscapeGate(terrain, true);
            int south = landscapeGate(terrain, false);
            return List.of(posts.getOrDefault("gate:" + north + ":-6", terrainPost(terrain, -6, north + 9)),
                    posts.getOrDefault("gate:" + north + ":6", terrainPost(terrain, 6, north + 9)),
                    posts.getOrDefault("gate:" + south + ":-6", terrainPost(terrain, -6, south - 9)),
                    posts.getOrDefault("gate:" + south + ":6", terrainPost(terrain, 6, south - 9)),
                    terrainPost(terrain, 34, -84), terrainPost(terrain, -34, -84),
                    terrainPost(terrain, -8, 76), terrainPost(terrain, 8, 76),
                    terrainPost(terrain, 0, north - 23), terrainPost(terrain, 0, south + 23));
        }
        BlockPos west = compactTower(terrain, 2);
        BlockPos east = compactTower(terrain, 3);
        return List.of(floor.offset(-6, 1, TOWN_NORTH_GATE + 9), floor.offset(6, 1, TOWN_NORTH_GATE + 9),
                floor.offset(-6, 1, TOWN_SOUTH_GATE - 9), floor.offset(6, 1, TOWN_SOUTH_GATE - 9),
                floor.offset(32, 1, -30), floor.offset(-32, 1, -30),
                floor.offset(-8, 1, 73), floor.offset(8, 1, 73),
                terrainPost(terrain, 0, -126), terrainPost(terrain, 0, 129),
                floor.offset(west.getX(), west.getY() + 11, west.getZ()),
                floor.offset(east.getX(), east.getY() + 11, east.getZ()));
    }

    private static BlockPos terrainPost(MarketTownHeightGrid terrain, int x, int z) {
        BlockPos pos = terrain.origin().offset(x, 0, z);
        return pos.atY(terrain.surfaceY(pos.getX(), pos.getZ()) + 1);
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
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && level.getBlockState(pos).getFluidState().isEmpty()
                && level.getBlockState(pos.above()).getFluidState().isEmpty()
                && level.getBlockState(pos.below()).getFluidState().isEmpty();
    }

    private static boolean hasUnoccupiedSpawnRoom(ServerLevel level, BlockPos pos) {
        if (!hasSpawnRoom(level, pos)) {
            return false;
        }
        var space = new net.minecraft.world.phys.AABB(pos.getX() + 0.12, pos.getY(), pos.getZ() + 0.12,
                pos.getX() + 0.88, pos.getY() + 1.95, pos.getZ() + 0.88);
        return level.getEntitiesOfClass(LivingEntity.class, space, entity -> entity.isAlive() && !entity.isSpectator())
                .isEmpty();
    }

    static BlockPos findTownNpcSpawn(ServerLevel level, PopulationTask task) {
        BlockPos post = task.pos();
        if (hasUnoccupiedSpawnRoom(level, post)) {
            return post;
        }
        if (TownHouseholdPlan.isHousehold(task) || task.kind() == PopulationKind.LIVESTOCK || task.kind() == PopulationKind.FARMER
                || task.kind() == PopulationKind.EXCHANGE_WORKER || task.role().equals("哨塔") || task.role().equals(WALL_PATROL)
                || task.role().startsWith("tavern_")) {
            return null;
        }
        boolean indoor = task.kind() == PopulationKind.VENDOR || task.kind() == PopulationKind.SPECIAL
                || task.kind() == PopulationKind.STALL;
        int radius = task.kind() == PopulationKind.GUARD || indoor ? 4 : 8;
        for (int distance = 0; distance <= radius; distance++) {
            for (int x = -distance; x <= distance; x++) {
                for (int z = -distance; z <= distance; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != distance) {
                        continue;
                    }
                    BlockPos column = post.offset(x, 0, z);
                    if (level.getChunkSource().getChunkNow(column.getX() >> 4, column.getZ() >> 4) == null
                            || !level.areEntitiesLoaded(ChunkPos.pack(column))) {
                        continue;
                    }
                    int surface = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                            column.getX(), column.getZ());
                    for (int dy : NPC_SPAWN_VERTICAL_OFFSETS) {
                        if (indoor && dy != 0) continue;
                        BlockPos candidate = column.offset(0, dy, 0);
                        if ((indoor || Math.abs(surface - candidate.getY()) <= 2) && hasUnoccupiedSpawnRoom(level, candidate)) {
                            return candidate;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static final int[] NPC_SPAWN_VERTICAL_OFFSETS = {0, 1, -1, 2, -2, 3, -3};

    static BlockPos findSpawnNear(ServerLevel level, BlockPos target, int maxRadius) {
        for (int radius = 0; radius <= maxRadius; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    if (level.getChunkSource().getChunkNow((target.getX() + dx) >> 4,
                            (target.getZ() + dz) >> 4) == null) {
                        continue;
                    }
                    for (int dy : new int[]{
                            0, 1, -1, 2, -2, 3, -3, 4, -4, 5, -5,
                            6, -6, 8, -8, 10, -10, 12, -12, 16, -16, 20, -20
                    }) {
                        BlockPos candidate = target.offset(dx, dy, dz);
                        if (candidate.getY() > level.getMinY()
                                && candidate.getY() < level.getMaxY()
                                && hasSpawnRoom(level, candidate)
                                && level.getBlockState(candidate)
                                .getFluidState().isEmpty()
                                && level.getBlockState(candidate.above()).getFluidState().isEmpty()
                                && level.getBlockState(candidate.below()).getFluidState().isEmpty()) {
                            return candidate;
                        }
                    }
                }
            }
        }
        return null;
    }

    static Entity spawnPopulationTask(ServerLevel level, PopulationTask task) {
        return switch (task.kind()) {
            case VENDOR -> VillageMarketStall.spawnTownPrincipal(level, task.pos(), 180.0F);
            case EXCHANGE_WORKER -> spawnExchangeWorker(level, task);
            case STALL -> {
                Villager vendor = net.minecraft.world.entity.EntityTypes.VILLAGER.spawn(
                        level,
                        task.pos(),
                        EntitySpawnReason.STRUCTURE
                );
                if (vendor == null) {
                    yield null;
                }
                vendor.setPersistenceRequired();
                vendor.setPermanentlyInvulnerable(true);
                vendor.setNoAi(true);
                vendor.setVillagerData(vendor.getVillagerData()
                        .withProfession(
                                level.registryAccess(),
                                STALL_PROFESSIONS.get(task.variant() % STALL_PROFESSIONS.size())
                        )
                        .withLevel(2));
                vendor.setVillagerXp(20);
                vendor.setCustomName(Component.literal(task.name()));
                vendor.setCustomNameVisible(false);
                vendor.addTag(task.tag());
                TownVillagerAppearance.dressStallholder(vendor);
                yield vendor;
            }
            case LIVESTOCK -> {
                var type = switch (task.variant()) { case 0 -> EntityTypes.SHEEP; case 1 -> EntityTypes.COW; default -> EntityTypes.BEE; };
                var animal = type.spawn(level, task.pos(), EntitySpawnReason.STRUCTURE);
                if (animal != null) {
                    animal.setPersistenceRequired();
                    animal.addTag(task.tag());
                }
                yield animal;
            }
            case FARMER -> {
                BlockPos composter = task.pos().east();
                if (!level.getBlockState(composter).is(Blocks.COMPOSTER)) yield null;
                var poi = level.getPoiManager();
                if (poi.getType(composter).isEmpty()) {
                    poi.add(composter, level.registryAccess().lookupOrThrow(Registries.POINT_OF_INTEREST_TYPE)
                            .getOrThrow(PoiTypes.FARMER));
                }
                var job = poi.take(type -> type.is(PoiTypes.FARMER), (type, pos) -> pos.equals(composter), composter, 1);
                if (job.isEmpty()) yield null;
                Villager farmer = EntityTypes.VILLAGER.spawn(level, task.pos(), EntitySpawnReason.STRUCTURE);
                if (farmer == null) {
                    poi.release(composter);
                    yield null;
                }
                farmer.setPersistenceRequired();
                farmer.setPermanentlyInvulnerable(true);
                farmer.setVillagerData(farmer.getVillagerData()
                        .withProfession(level.registryAccess(), VillagerProfession.FARMER));
                farmer.setVillagerXp(1);
                if (!task.name().isBlank()) farmer.setCustomName(Component.literal(task.name()));
                farmer.refreshBrain(level);
                farmer.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(level.dimension(), composter));
                farmer.getInventory().addItem(new ItemStack(Items.WHEAT_SEEDS, 32));
                TownVillagerAppearance.dressFarmer(farmer);
                farmer.addTag(task.tag());
                yield farmer;
            }
            case FAMILY -> {
                TownResident resident = TownResident.spawn(
                        level,
                        task.pos(),
                        task.variant(),
                        task.name()
                );
                if (resident == null) {
                    yield null;
                }
                resident.addTag(task.tag());
                if (TownHouseholdPlan.isHousehold(task)) {
                    ResidentSchedule.assign(resident, task.role(), task.route());
                }
                yield resident;
            }
            case SPECIAL -> {
                TownResident resident = TownResident.spawnSpecial(
                        level,
                        task.pos(),
                        task.variant(),
                        task.name()
                );
                if (resident == null) {
                    yield null;
                }
                resident.addTag(task.tag());
                resident.setNpcType(task.role());
                var storyProfile = ServerStoryResidents.forRole(task.role());
                if (storyProfile != null) resident.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(storyProfile.prop()));
                if (task.role().equals("tavern_drinker")) {
                    resident.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GLASS_BOTTLE));
                }
                yield resident;
            }
            case GUARD -> {
                MarketGuard guard = MarketGuard.spawn(
                        level,
                        task.pos(),
                        guardFacing(task.role()),
                        task.role()
                );
                if (guard == null) {
                    yield null;
                }
                guard.addTag(task.tag());
                MarketTownHeightGrid terrain = MarketOutpostWorldgen.compactTerrain(level);
                if (!task.route().isEmpty()) {
                    guard.setRoute(task.route());
                } else if (terrain != null && task.role().endsWith("巡逻")) {
                    int[][] points = switch (task.role()) {
                        case "东街巡逻" -> terrain.expanded() ? new int[][]{{34, -100}, {34, -84}, {34, -63}, {34, -42}}
                                : new int[][]{{33, -42}, {33, -18}, {33, 13}, {28, 38}};
                        case "西街巡逻" -> terrain.expanded() ? new int[][]{{-34, -100}, {-34, -84}, {-34, -63}, {-34, -42}}
                                : new int[][]{{-33, -42}, {-33, -18}, {-33, 13}, {-28, 38}};
                        case "北郊巡逻" -> terrain.expanded() ? new int[][]{{0, -188}, {-10, -189}, {0, -178}, {10, -189}}
                                : new int[][]{{0, -131}, {-10, -128}, {0, -119}, {10, -127}};
                        default -> terrain.expanded() ? new int[][]{{0, 190}, {11, 193}, {0, 180}, {-9, 193}}
                                : new int[][]{{0, 129}, {11, 128}, {0, 119}, {-9, 129}};
                    };
                    guard.setRoute(java.util.Arrays.stream(points).map(point -> terrainPost(terrain, point[0], point[1])).toList());
                }
                yield guard;
            }
        };
    }

    private static Villager spawnExchangeWorker(ServerLevel level, PopulationTask task) {
        BlockPos job = task.route().getFirst();
        if (!level.areEntitiesLoaded(ChunkPos.pack(job))) return null;
        BlockState desk = level.getBlockState(job);
        ResourceKey<VillagerProfession> profession = desk.is(Blocks.SMITHING_TABLE) ? VillagerProfession.TOOLSMITH
                : desk.is(Blocks.CARTOGRAPHY_TABLE) ? VillagerProfession.CARTOGRAPHER
                : desk.is(Blocks.BREWING_STAND) ? VillagerProfession.CLERIC
                : desk.is(Blocks.COMPOSTER) ? VillagerProfession.FARMER
                : desk.is(Blocks.BLAST_FURNACE) ? VillagerProfession.ARMORER
                : desk.is(Blocks.GRINDSTONE) ? VillagerProfession.WEAPONSMITH
                : desk.is(Blocks.LECTERN) ? VillagerProfession.LIBRARIAN : null;
        if (profession == null) return null;
        var poiKey = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, profession.identifier());
        var poi = level.getPoiManager();
        if (poi.getType(job).isEmpty()) {
            poi.add(job, level.registryAccess().lookupOrThrow(Registries.POINT_OF_INTEREST_TYPE).getOrThrow(poiKey));
        }
        if (poi.take(type -> type.is(poiKey), (type, pos) -> pos.equals(job), job, 1).isEmpty()) return null;
        Villager worker = EntityTypes.VILLAGER.spawn(level, task.pos(), EntitySpawnReason.STRUCTURE);
        if (worker == null) {
            poi.release(job);
            return null;
        }
        worker.setPersistenceRequired();
        worker.setVillagerData(worker.getVillagerData().withProfession(level.registryAccess(), profession));
        // Lock the profession without granting trades or experience levels above novice.
        worker.setVillagerXp(1);
        worker.refreshBrain(level);
        worker.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(level.dimension(), job));
        worker.addTag(task.tag());
        return worker;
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
        EXCHANGE_WORKER,
        FARMER,
        FAMILY,
        LIVESTOCK,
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
            String tag,
            List<BlockPos> route
    ) {
        PopulationTask(PopulationKind kind, BlockPos pos, String name, int variant, String role, String tag) {
            this(kind, pos, name, variant, role, tag, List.of());
        }

        PopulationTask at(BlockPos spawn) {
            return new PopulationTask(kind, spawn, name, variant, role, tag, route);
        }
    }

    @FunctionalInterface
    interface Setter {
        void set(BlockPos pos, BlockState state);

        default void anchorToGround(int x, int y, int z) {}

        default void lightIfOpen(BlockPos pos) {
        }

        default void finishLandscape() {}

        default void townFoundation(int x, int z, int bottom, int top) {
        }

        default void emblem(BlockPos pos, BlockState state, TownEmblemTile tile) {
            set(pos, state);
        }

        default void clearWalkway(int x, int z, int bottom, int top) {}

        default void clearAbove(int x, int y, int z) {
        }

        default void northTrailhead(BlockPos pos) {}

        default void builtHarbor(MarketTownHeightGrid.Harbor harbor) {}

        default void npcPost(String role, BlockPos pos) {
        }

        default void npcRoute(String role, List<BlockPos> route) {
        }

        default void sign(BlockPos pos, String[] lines) {
            sign(pos, Blocks.SPRUCE_SIGN.defaultBlockState(), lines, false);
        }

        default void sign(BlockPos pos, BlockState state, String[] lines, boolean glowing) {
            throw new UnsupportedOperationException("Signs require a town generation plan");
        }

        default void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
            for (int y = y1; y <= y2; y++) {
                for (int x = x1; x <= x2; x++) {
                    for (int z = z1; z <= z2; z++) {
                        set(new BlockPos(x, y, z), state);
                    }
                }
            }
        }
    }

    @FunctionalInterface
    interface HeightSampler {
        int surfaceY(int x, int z);
    }

    record AuthoredEntrance(int length, int level, Set<BlockPos> columns) {}

    interface TemplatePlacer {
        Vec3i size(Identifier id);

        default boolean hasPlaced(Identifier id) { return false; }

        default AuthoredEntrance authoredEntrance(Identifier id, Vec3i size, Rotation rotation, Mirror mirror,
                                                   BlockPos door, Direction front) {
            return new AuthoredEntrance(0, 2 * door.getY(), Set.of());
        }

        default void householdBeds(Identifier id, BlockPos anchor, Vec3i size, Rotation rotation, Mirror mirror,
                                   Setter setter, String address, BlockPos porch) {}

        default List<BlockPos> occupiedColumns(Identifier id) {
            return List.of();
        }

        default Set<BlockPos> thresholdObstructions(Identifier id, Vec3i size, Rotation rotation, Mirror mirror,
                                                     BlockPos door, Direction front) {
            return Set.of();
        }

        default List<BlockPos> foundation(Identifier id) {
            return List.of();
        }

        default boolean place(Identifier id, BlockPos origin, Rotation rotation, BoundingBox chunkBounds, RandomSource random) {
            return place(id, origin, rotation, Mirror.NONE, chunkBounds, random);
        }

        boolean place(Identifier id, BlockPos origin, Rotation rotation, Mirror mirror,
                      BoundingBox chunkBounds, RandomSource random);
    }

    private record DistrictLot(String name, int x, int z, Rotation rotation, String role,
                               int npcX, int npcY, int npcZ) {
        DistrictLot(String name, int x, int z, Rotation rotation, String role) {
            this(name, x, z, rotation, role, 0, -1, 0);
        }
    }

    private record RoadBridge(int x, int z1, int z2, int landing) {
    }

    private record StreetGrade(long key, int y) {
    }

    private record Frontage(int x, int z, int y) {
    }

    private static final class Builder {
        private final BlockPos floor;
        private final Setter setter;
        private final BoundingBox bounds;
        private final HeightSampler heightSampler;
        private final int[][] landscapeGround;
        private final int[][] wallDeck;
        private final TemplatePlacer templatePlacer;
        private final boolean planned;
        private final MarketTownHeightGrid terrain;
        private final int reserveRadius;
        private final boolean[][] reserved;
        private final boolean[][] roadMask;
        private final List<int[]> roadCells = new ArrayList<>();
        private final List<BoundingBox> buildings = new ArrayList<>();
        private final List<Frontage> frontages = new ArrayList<>();
        private final Set<String> chapterPosts = new HashSet<>();
        private final List<Frontage> guardFrontages = new ArrayList<>();
        private final Set<Frontage> doorFrontages = new HashSet<>();
        private final List<int[]> gradedShoulders = new ArrayList<>();
        private final Set<Long> slabRoads = new HashSet<>();
        private final List<int[]> waypoints = new ArrayList<>();
        private final Set<Long> waypointKeys = new HashSet<>();
        private final Map<Long, PathStyle> plannedRoads = new HashMap<>();
        private final Map<Long, Integer> pavedGrounds = new HashMap<>();
        private final Map<Long, Integer> streetWidths = new HashMap<>();
        private final Set<Long> connectedPavement = new HashSet<>();
        private final Set<Long> districtPavement = new HashSet<>();
        private final List<TownFrontageRoutes.Route> collectors = new ArrayList<>();
        private final List<TownFrontageRoutes.Route> terraceLinks = new ArrayList<>();
        private List<TownFrontageRoutes.Cell> mainRoads = List.of();
        private final Map<Integer, TownShoreLanding> approachLandings = new HashMap<>();
        private final Map<Long, Integer> visibleStreetLamps = new HashMap<>();
        private boolean flatSite;
        private BoundingBox harborBounds;
        private int harborDeck;
        private int harborApproachStart = -15;
        private int harborApproachY;
        private int elevation;
        private long layoutSeed;

        private int layoutInt(int salt, int bound) {
            return new SplittableRandom(layoutSeed ^ salt * 0x9E3779B97F4A7C15L).nextInt(bound);
        }

        private int streetAmplitude(int salt) {
            if (!terrain.sixRings()) return 12;
            return (9 + layoutInt(salt, 20)) * (layoutInt(salt + 1, 2) == 0 ? 1 : -1);
        }

        private Builder(
                BlockPos floor,
                Setter setter,
                BoundingBox bounds,
                HeightSampler heightSampler,
                TemplatePlacer templatePlacer,
                MarketTownHeightGrid terrain
        ) {
            this.floor = floor;
            this.setter = setter;
            this.bounds = bounds;
            this.heightSampler = heightSampler;
            this.templatePlacer = templatePlacer;
            this.planned = terrain != null;
            this.terrain = terrain;
            reserveRadius = terrain != null && terrain.adaptiveLayout() ? terrain.extent()
                    : MarketTownHeightGrid.LANDSCAPE_EXTENT;
            reserved = new boolean[reserveRadius * 2 + 1][reserveRadius * 2 + 1];
            roadMask = new boolean[reserveRadius * 2 + 1][reserveRadius * 2 + 1];
            landscapeGround = terrain != null && terrain.landscaped()
                    ? new int[terrain.extent() * 2 + 1][terrain.extent() * 2 + 1] : null;
            if (landscapeGround != null) {
                int marketFloor = marketSquareFloor(terrain);
                int extent = terrain.extent();
                for (int x = -extent; x <= extent; x++) {
                    for (int z = -extent; z <= extent; z++) {
                        landscapeGround[x + extent][z + extent] = landscapeY(terrain, x, z, marketFloor) - floor.getY();
                    }
                }
            }
            wallDeck = landscaped() ? buildWallDeck() : null;
        }

        // Raise the deck above the terrain and limit adjacent deck heights to a one-block rise.
        private int[][] buildWallDeck() {
            int radius = townRadius();
            int size = radius * 2 + 1;
            int[][] deck = new int[size][size];
            for (int x = 0; x < size; x++) {
                for (int z = 0; z < size; z++) {
                    int px = x - radius;
                    int pz = z - radius;
                    int gate = gate(pz < 0);
                    int y = Math.abs(px) <= 14 && Math.abs(pz - gate) <= 9
                            ? gateGround(pz < 0) + GATE_WALK_HEIGHT : groundAt(px, pz) + LANDSCAPE_WALL_WALK;
                    if (x > 0) y = Math.max(y, deck[x - 1][z] - 1);
                    if (z > 0) y = Math.max(y, deck[x][z - 1] - 1);
                    deck[x][z] = y;
                }
            }
            for (int x = size - 1; x >= 0; x--) {
                for (int z = size - 1; z >= 0; z--) {
                    if (x + 1 < size) deck[x][z] = Math.max(deck[x][z], deck[x + 1][z] - 1);
                    if (z + 1 < size) deck[x][z] = Math.max(deck[x][z], deck[x][z + 1] - 1);
                }
            }
            return deck;
        }

        private boolean expanded() {
            return terrain != null && terrain.expanded();
        }

        private boolean landscaped() {
            return landscapeGround != null;
        }

        private boolean gradedStreets() {
            return terrain != null && terrain.gradedStreets();
        }

        private int gateGround(int gate) {
            return gateGround(gate < 0);
        }

        private int gateGround(boolean north) {
            int gate = gate(north);
            int market = marketSquareFloor(terrain) - floor.getY();
            int grade = Math.clamp(sampleGround(-7, 7, gate - 10, gate + 10) + 2, market - 28, market + 28);
            if (!terrain.settledCity()) return grade;
            // Both approaches preserve the fixed gate deck when fitting half-steps over water.
            for (int dz = -GATE_HALF_DEPTH - 32; dz <= GATE_HALF_DEPTH + 32; dz++) {
                int freeRun = Math.max(0, Math.abs(dz) - GATE_HALF_DEPTH);
                for (int x = -mainStreetHalfWidth(this) - 3; x <= mainStreetHalfWidth(this) + 3; x++) {
                    if (waterDepth(x, gate + dz) > 0)
                        grade = Math.max(grade, nativeGroundAt(x, gate + dz) + 1 - freeRun / 2);
                }
            }
            return grade;
        }

        private int gate(boolean north) {
            return landscaped() ? landscapeGate(terrain, north) : townGateZ(expanded(), north);
        }

        private int townRadius() {
            return expanded() ? (int) Math.ceil(DISTRICT_RADIUS * terrain.cityScale()) : TOWN_RADIUS;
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
            fillAtLevel(x1, elevation + y1, z1, x2, elevation + y2, z2, state);
        }

        private void fillAtLevel(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
            BlockPos min = floor.offset(x1, y1, z1);
            BlockPos max = floor.offset(x2, y2, z2);
            int minX = Math.max(Math.min(min.getX(), max.getX()), bounds.minX());
            int maxX = Math.min(Math.max(min.getX(), max.getX()), bounds.maxX());
            int minY = Math.max(Math.min(min.getY(), max.getY()), bounds.minY());
            int maxY = Math.min(Math.max(min.getY(), max.getY()), bounds.maxY());
            int minZ = Math.max(Math.min(min.getZ(), max.getZ()), bounds.minZ());
            int maxZ = Math.min(Math.max(min.getZ(), max.getZ()), bounds.maxZ());
            if (minX <= maxX && minY <= maxY && minZ <= maxZ) {
                setter.fill(minX, minY, minZ, maxX, maxY, maxZ, state);
            }
        }

        private void clear(int x1, int x2, int y1, int y2, int z1, int z2) {
            fill(x1, x2, y1, y2, z1, z2, Blocks.AIR.defaultBlockState());
        }

        private int groundAt(int x, int z) {
            if (landscaped() && Math.abs(x) <= terrain.extent() && Math.abs(z) <= terrain.extent()) {
                return landscapeGround[x + terrain.extent()][z + terrain.extent()];
            }
            return nativeGroundAt(x, z);
        }

        private int nativeGroundAt(int x, int z) {
            int surface = heightSampler.surfaceY(
                    floor.getX() + x,
                    floor.getZ() + z
            ) - floor.getY();
            return planned ? surface : Math.max(-24, Math.min(24, surface));
        }

        private Rotation rotationFor(Direction facing) {
            if (planned) {
                return switch (facing) {
                    case EAST -> Rotation.COUNTERCLOCKWISE_90;
                    case WEST -> Rotation.CLOCKWISE_90;
                    default -> TownMarketTownBuilder.rotationFor(facing);
                };
            }
            return TownMarketTownBuilder.rotationFor(facing);
        }

        private boolean hasTownFoundation(int x, int z) {
            return landscaped() && wallDistance(x, z) <= 3;
        }

        private void townFoundation(int x, int z, int top) {
            int worldY = floor.getY() + top;
            setter.townFoundation(floor.getX() + x, floor.getZ() + z, worldY - 19, worldY);
        }

        private void anchorToGround(int x, int y, int z) {
            setter.anchorToGround(floor.getX() + x, floor.getY() + y, floor.getZ() + z);
        }

        private void farmSurface(int x, int z, int y, BlockState surface) {
            if (terrain.finishedEarthworks() && surface.is(Blocks.WATER)) {
                earthwork(x, z, y - 1, 3, surface);
                setAtLevel(x, y - 2, z, Blocks.MUD_BRICKS.defaultBlockState());
            } else {
                earthwork(x, z, y, 2, surface);
            }
        }

        private void earthwork(int x, int z, int y, int clearance, BlockState paving) {
            int ground = groundAt(x, z);
            int depth = waterDepth(x, z);
            boolean foundation = hasTownFoundation(x, z);
            if (terrain != null && terrain.livedInTown() && depth == 0)
                anchorToGround(x, Math.min(y - 2, Math.min(ground, nativeGroundAt(x, z)) - 2), z);
            if (foundation) townFoundation(x, z, Math.min(y, ground) - 4);
            if (terrain != null && terrain.finishedRoads() && paving.is(Blocks.STONE_BRICK_SLAB)) {
                int bed = Math.min(ground, nativeGroundAt(x, z)) - depth;
                fillAtLevel(x, Math.min(bed - 2, y - 1), z, x, y - 1, z, Blocks.STONE_BRICKS.defaultBlockState());
            } else if (planned && depth >= 2 && (paving.is(Blocks.SPRUCE_PLANKS)
                    || terrain.finishedRoads() && paving.is(Blocks.SPRUCE_SLAB))) {
                if (Math.floorMod(z, 5) == 0 && Math.floorMod(x, 2) == 0) {
                    int bed = Math.min(ground, nativeGroundAt(x, z)) - depth;
                    fillAtLevel(x, Math.min(bed, y - 1), z, x, y - 1, z, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                }
            } else {
                boolean soil = landscaped() && (paving.is(Blocks.FARMLAND) || paving.is(Blocks.GRASS_BLOCK)
                        || paving.is(Blocks.COARSE_DIRT) || paving.is(Blocks.DIRT_PATH) || paving.is(Blocks.WATER));
                fillAtLevel(x, Math.min(ground, y) - 2, z, x, y - 1, z,
                        soil ? Blocks.DIRT.defaultBlockState() : foundation ? Blocks.STONE_BRICKS.defaultBlockState()
                                : Blocks.COBBLESTONE.defaultBlockState());
            }
            if (expanded()) {
                setter.clearAbove(floor.getX() + x, floor.getY() + y + 1, floor.getZ() + z);
                fillAtLevel(x, y + 1, z, x, Math.max(ground, y + clearance), z, Blocks.AIR.defaultBlockState());
            } else {
                fillAtLevel(x, y + 1, z, x, Math.max(ground + 2, y + clearance), z,
                        Blocks.AIR.defaultBlockState());
            }
            setAtLevel(x, y, z, paving);
        }

        private void gradeSurface(int x, int z, int y, int clearance, BlockState paving) {
            int ground = groundAt(x, z);
            int bed = ground - waterDepth(x, z);
            if (terrain != null && terrain.ruralSettlements() && waterDepth(x, z) == 0) {
                // Continue below the bottom of the pad even where the terrain sample hides a cavity.
                anchorToGround(x, Math.min(Math.min(bed, nativeGroundAt(x, z)), y) - 3, z);
            }
            if (hasTownFoundation(x, z)) {
                townFoundation(x, z, Math.min(bed, y) - 4);
                fillAtLevel(x, Math.min(bed, y) - 3, z, x, y - 1, z, Blocks.STONE_BRICKS.defaultBlockState());
            } else {
                fillAtLevel(x, Math.min(bed, y) - 2, z, x, y - 1, z, Blocks.COBBLESTONE.defaultBlockState());
            }
            if (terrain != null && terrain.finishedRoads() && !paving.is(Blocks.GRASS_BLOCK)) {
                setter.clearAbove(floor.getX() + x, floor.getY() + y + 1, floor.getZ() + z);
            }
            fillAtLevel(x, y + 1, z, x, Math.max(ground, y + clearance), z, Blocks.AIR.defaultBlockState());
            setAtLevel(x, y, z, paving);
        }

        private boolean suitableInfill(int x1, int x2, int z1, int z2, int top) {
            for (int x : new int[]{x1, x2}) {
                for (int z : new int[]{z1, z2}) {
                    if (!insideDistrict(x, z, 5) || Math.abs(groundAt(x, z) - top) > 7) {
                        return false;
                    }
                }
            }
            return true;
        }

        private boolean insideWallFootprint(int x1, int x2, int z1, int z2) {
            for (int x = x1; x <= x2; x++) {
                for (int z = z1; z <= z2; z++) {
                    if (!insideDistrict(x, z, 7)) return false;
                }
            }
            return true;
        }

        private boolean farmSite(int x1, int x2, int z1, int z2, int top, int slope) {
            int extent = terrain.extent();
            if (x1 < -extent || x2 > extent || z1 < -extent || z2 > extent
                    || !canReserve(x1, x2, z1, z2)) return false;
            for (int x = x1; x <= x2; x++) {
                for (int z = z1; z <= z2; z++) {
                    if (wallDistance(x, z) < 9 || waterDepth(x, z) > 0
                            || Math.abs(groundAt(x, z) - top) > slope) return false;
                }
            }
            return true;
        }

        private boolean buildableDistrictLot(DistrictLot lot, int x1, int x2, int z1, int z2, int top) {
            int wet = 0;
            int rise = 0;
            for (int x : new int[]{x1, (x1 + x2) / 2, x2}) {
                for (int z : new int[]{z1, (z1 + z2) / 2, z2}) {
                    if (waterDepth(x, z) > 2) wet++;
                    rise = Math.max(rise, Math.abs(groundAt(x, z) - top));
                }
            }
            boolean shore = lot.name().equals("leviathan_lighthouse") || lot.name().contains("airship");
            int earthwork = terrain.largeCity() ? 25 : lot.role() == null ? 18 : 14;
            return wet <= (shore ? 7 : 2) && rise <= earthwork;
        }

        private boolean buildableLot(int x1, int x2, int z1, int z2, int top) {
            int wet = 0;
            int maxSlope = 0;
            for (int x : new int[]{x1, (x1 + x2) / 2, x2}) {
                for (int z : new int[]{z1, (z1 + z2) / 2, z2}) {
                    if (waterDepth(x, z) > 2) {
                        wet++;
                    }
                    maxSlope = Math.max(maxSlope, Math.abs(groundAt(x, z) - top));
                }
            }
            return wet <= 1 && maxSlope <= (terrain.largeCity() ? 25 : 15);
        }

        private int waterDepth(int x, int z) {
            return planned ? terrain.waterDepth(floor.getX() + x, floor.getZ() + z) : 0;
        }

        private boolean canExtendLane(int x, int z) {
            return insideDistrict(x, z, 8) && (!planned || waterDepth(x, z) <= 2);
        }

        private int[] nearestWaypoint(int x, int z, int radius) {
            int[] nearest = null;
            int distance = radius * radius + 1;
            for (int[] point : waypoints) {
                int dx = point[0] - x;
                int dz = point[1] - z;
                int next = dx * dx + dz * dz;
                if (next < distance && roadMaskAt(point[0], point[1])) {
                    nearest = point;
                    distance = next;
                }
            }
            return nearest;
        }

        private void placeStreetSquaresAndLights() {
            int index = 0;
            for (int[] point : waypoints) {
                if (++index % 4 != 0) {
                    continue;
                }
                int side = index % 3 == 0 ? -1 : 1;
                int x = point[0] - point[3] * 4 * side;
                int z = point[1] + point[2] * 4 * side;
                if (!canDecorateGap(x, z) || waterDepth(x, z) > 0 || !isRoadNear(x, z, 2)) {
                    continue;
                }
                setGround(x, 1, z, Blocks.STONE_BRICKS.defaultBlockState());
                setGround(x, 2, z, Blocks.SPRUCE_FENCE.defaultBlockState());
                setGround(x, 3, z, Blocks.LANTERN.defaultBlockState());
                reserve(x, x, z, z);
            }
        }

        private void addWaypoint(int x, int z, int dx, int dz) {
            if (canPaintRoad(x, x, z, z) && waypointKeys.add(ChunkPos.pack(x, z))) {
                int tx = Math.abs(dx) > Math.abs(dz) ? Integer.signum(dx) : 0;
                int tz = tx == 0 ? Integer.signum(dz) : 0;
                if (tx != 0 || tz != 0) {
                    waypoints.add(new int[]{x, z, tx, tz});
                }
            }
        }

        private void planRoad(int x, int z, PathStyle style) {
            long key = ChunkPos.pack(x, z);
            if (!pavedGrounds.containsKey(key)) {
                plannedRoads.merge(key, style, (old, next) -> old == PathStyle.MAIN ? old : next);
            }
            markRoad(x, x, z, z);
        }

        private void markPaved(int x, int z, int y) {
            pavedGrounds.put(ChunkPos.pack(x, z), y);
            markRoad(x, x, z, z);
        }

        private void paintPlannedRoads() {
            if (gradedStreets()) {
                paintGradedSideStreets();
                return;
            }
            for (int[] road : roadCells) {
                int x = road[0];
                int z = road[1];
                PathStyle style = plannedRoads.get(ChunkPos.pack(x, z));
                if (style == null) {
                    continue;
                }
                int depth = waterDepth(x, z);
                BlockState paving = depth >= 2 ? Blocks.SPRUCE_PLANKS.defaultBlockState()
                        : pathBlock(style, pathHash(x, z, 910));
                int y = groundAt(x, z) + (depth >= 2 ? 1 : 0);
                for (int gate : new int[]{gate(true), gate(false)}) {
                    int distance = Math.abs(z - gate);
                    if (Math.abs(x) < 7 && distance <= 23) {
                        int gateHeight = sampleGround(-12, 12, gate - 6, gate + 6);
                        int grade = Math.max(0, distance - (terrain.farmApproaches() ? 10 : 7));
                        y = Math.max(gateHeight - grade, Math.min(gateHeight + grade, y));
                    }
                }
                if (Math.abs(x) <= 7 && z >= 78 && z <= 89) {
                    int plaza = pavedGrounds.getOrDefault(ChunkPos.pack(0, 77), groundAt(0, 77));
                    int grade = (z - 77) / 2;
                    y = Math.max(plaza - grade, Math.min(plaza + grade, y));
                }
                earthwork(x, z, y, 4, paving);
                pavedGrounds.put(ChunkPos.pack(x, z), y);
            }
        }

        private TownShoreLanding approachLanding(int gate) {
            return approachLandings.computeIfAbsent(gate, ignored -> {
                int direction = Integer.signum(gate);
                int limit = terrain.extent() - Math.abs(gate);
                int end = terrain.contourStreets() ? outerRoadDistance(terrain, gate) : limit - 3;
                int searchLimit = terrain.contourStreets() ? Math.min(limit - 2, end + 34) : limit - 2;
                IntUnaryOperator center = distance -> farmApproachX(terrain, gate, gate + direction * distance);
                if (!terrain.finishedRoads()) return new TownShoreLanding(center.applyAsInt(end), end);
                return TownShoreLanding.find(checkpointDistance(terrain) + (terrain.contourStreets() ? 32 : 9), end,
                        searchLimit, center, (x, d) -> {
                    int z = gate + direction * d;
                    int ground = groundAt(x, z);
                    // The center, both shoulders, and one row past the road end must be dry.
                    for (int dx : new int[]{-6, 0, 6}) for (int dz : new int[]{-2, 0, 2}) {
                        if (waterDepth(x + dx, z + dz) > 0 || Math.abs(groundAt(x + dx, z + dz) - ground) > 5) {
                            return false;
                        }
                    }
                    return true;
                });
            });
        }

        private int approachCenter(int gate, int z) {
            int base = farmApproachX(terrain, gate, z);
            if (!terrain.finishedRoads()) return base;
            int start = checkpointDistance(terrain) + 9;
            int distance = Math.abs(z - gate);
            if (distance <= start) return base;
            TownShoreLanding landing = approachLanding(gate);
            return landing.center(distance, start, base, farmApproachX(terrain, gate,
                    gate + Integer.signum(gate) * landing.distance()));
        }

        private void paveStreet(int z1, int z2, int from, int to, IntUnaryOperator center,
                                boolean farm, boolean bridges) {
            int reach = (z2 - z1 + (terrain.finishedRoads() ? 0 : 1)) / 2;
            if (farm && z1 < gate(true)) from = Math.clamp(from, to - reach, to + reach);
            else to = Math.clamp(to, from - reach, from + reach);
            RoadBridge bridge = bridges ? findRoadBridge(z1, z2, from, to, center, farm) : null;
            if (bridge == null) {
                paveStreetSection(z1, z2, from, to, center, farm);
                return;
            }
            paveStreetSection(z1, bridge.z1(), from, bridge.landing(), center, farm);
            paveStreetSection(bridge.z2(), z2, bridge.landing(), to, center, farm);
            placeRoadBridge(bridge);
        }

        private void paveStreetSection(int z1, int z2, int from, int to, IntUnaryOperator center, boolean farm) {
            int length = z2 - z1;
            int[] terrainRows = new int[length + 1];
            if (landscaped()) {
                for (int i = 0; i <= length; i++) {
                    int z = z1 + i;
                    int x = center.applyAsInt(z);
                    int half = farm ? 6 : 4;
                    int low = groundAt(x - half, z);
                    int high = groundAt(x + half, z);
                    terrainRows[i] = Math.floorDiv(low + 2 * groundAt(x, z) + high + 2, 4);
                    if (farm && terrain.finishedRoads() && Math.abs(z - gate(z < 0)) > checkpointDistance(terrain) + 9) {
                        for (int dx : new int[]{-half, 0, half}) {
                            if (waterDepth(x + dx, z) > 0) {
                                terrainRows[i] = Math.max(terrainRows[i], groundAt(x + dx, z) + 1);
                            }
                        }
                    }
                }
            }
            if (terrain.finishedRoads()) {
                int[] levels = TownRoadGrades.fitHalfSteps(from, to, terrainRows);
                int width = terrain.civicLayout() ? mainStreetHalfWidth(this) : farm ? 6 : 4;
                if (terrain.adaptiveLayout()) {
                    paveAdaptiveStreet(z1, center, width, levels);
                } else for (int i = 0; i <= length; i++) {
                    int z = z1 + i;
                    paveStreetRow(center.applyAsInt(z), z, Math.floorDiv(levels[i] - 1, 2), width, farm,
                            null, (levels[i] & 1) != 0);
                }
                return;
            }
            int[] grades = landscaped() ? TownRoadGrades.fit(from, to, terrainRows) : new int[length + 1];
            grades[0] = from;
            for (int i = 1; !landscaped() && i <= length; i++) {
                int z = z1 + i;
                int remaining = (length + 1) / 2 - (i / 2 + (i == length && i % 2 != 0 ? 1 : 0));
                int step = i % 2 == 0 || i == length ? 1 : 0;
                int terrainY = (groundAt(center.applyAsInt(z - 3), z - 3) + 2 * groundAt(center.applyAsInt(z), z)
                        + groundAt(center.applyAsInt(z + 3), z + 3) + 2) / 4;
                grades[i] = Math.clamp(terrainY, Math.max(grades[i - 1] - step, to - remaining),
                        Math.min(grades[i - 1] + step, to + remaining));
            }
            for (int i = 0; i <= length; i++) {
                int z = z1 + i;
                int y = grades[i];
                Direction ascent = i > 0 && grades[i - 1] < y ? Direction.SOUTH
                        : i < length && grades[i + 1] < y ? Direction.NORTH : null;
                paveStreetRow(center.applyAsInt(z), z, y, farm ? (landscaped() ? 6 : 3) : (landscaped() ? 4 : 2), farm, ascent);
            }
        }

        private void paveAdaptiveStreet(int firstZ, IntUnaryOperator center, int halfWidth, int[] base) {
            int[] wet = new int[base.length];
            Arrays.fill(wet, Integer.MIN_VALUE);
            for (int i = 0; i < wet.length; i++) {
                int z = firstZ + i, x = center.applyAsInt(z);
                int next = center.applyAsInt(firstZ + Math.min(i + 1, wet.length - 1));
                for (int px = Math.min(x, next) - halfWidth; px <= Math.max(x, next) + halfWidth; px++) {
                    if (waterDepth(px, z) > 0) wet[i] = Math.max(wet[i], 2 * (nativeGroundAt(px, z) + 2));
                }
            }
            int[] levels = TownRoadGrades.raiseOverWater(base, wet);
            for (int i = 0; i < levels.length; i++) {
                int z = firstZ + i, x = center.applyAsInt(z);
                int next = center.applyAsInt(firstZ + Math.min(i + 1, levels.length - 1));
                boolean bridge = wet[i] != Integer.MIN_VALUE;
                int y = TownRoadGrades.pavementY(levels[i]);
                if (!bridge && x == next) {
                    paveStreetRow(x, z, y, halfWidth, false, null, (levels[i] & 1) != 0);
                    continue;
                }
                int left = Math.min(x, next) - halfWidth, right = Math.max(x, next) + halfWidth;
                for (int px = left; px <= right; px++) {
                    long key = ChunkPos.pack(px, z);
                    if (pavedGrounds.containsKey(key) || !canPaintRoad(px, px, z, z)) continue;
                    if (bridge) paveBridgeDeck(px, z, levels[i], Math.abs(px - x) <= 2);
                    else paveHalfStep(px, z, levels[i], formalStreetSurface(z, px - x, halfWidth));
                    if (terrain.civicCrossroads()) streetWidths.put(key, 2 * halfWidth + 1);
                }
                if (bridge) for (int side : new int[]{-1, 1}) {
                    int rail = side < 0 ? left - 1 : right + 1;
                    if (!canDecorateGap(rail, z)) continue;
                    setAtLevel(rail, y, z, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                    setAtLevel(rail, y + 1, z, Blocks.SPRUCE_FENCE.defaultBlockState());
                    if (Math.floorMod(z, 8) == 0) setAtLevel(rail, y + 2, z, Blocks.LANTERN.defaultBlockState());
                    reserve(rail, rail, z, z);
                }
            }
        }

        private void paveBridgeDeck(int x, int z, int level, boolean pier) {
            paveBridgeDeck(x, z, level, pier, Direction.Axis.Z);
        }

        private void paveBridgeDeck(int x, int z, int level, boolean pier, Direction.Axis along) {
            int row = along == Direction.Axis.Z ? z : x;
            int y = TownRoadGrades.pavementY(level);
            int bed = nativeGroundAt(x, z) - waterDepth(x, z);
            // Preserve water under the deck. Only piers and the row beam touch the channel.
            if (pier && Math.floorMod(row, 8) < 2) {
                fillAtLevel(x, Math.min(bed - 1, y - 1), z, x, y - 1, z, Blocks.STONE_BRICKS.defaultBlockState());
            } else if (waterDepth(x, z) == 0) {
                fillAtLevel(x, Math.min(bed - 1, y - 1), z, x, y - 1, z, Blocks.STONE_BRICKS.defaultBlockState());
            } else if (Math.floorMod(row, 4) == 0 || (level & 1) != 0) {
                var cross = along == Direction.Axis.Z ? Direction.Axis.X : Direction.Axis.Z;
                setAtLevel(x, y - 1, z, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, cross));
            }
            setter.clearAbove(floor.getX() + x, floor.getY() + y + 1, floor.getZ() + z);
            setAtLevel(x, y, z, ((level & 1) != 0 ? Blocks.SPRUCE_SLAB : Blocks.SPRUCE_PLANKS).defaultBlockState());
            protectWalkway(x, z, y, 3);
            markPaved(x, z, y);
            if ((level & 1) != 0) slabRoads.add(ChunkPos.pack(x, z));
        }

        private void paveStreetRow(int centerX, int z, int y, int halfWidth, boolean farm, Direction ascent) {
            paveStreetRow(centerX, z, y, halfWidth, farm, ascent, false);
        }

        private void paveStreetRow(int centerX, int z, int y, int halfWidth, boolean farm, Direction ascent, boolean slab) {
            if (terrain.repairLayout() && ascent == null) {
                if (z % 6 == 0) addWaypoint(centerX, z, 0, 1);
                for (int offset = -halfWidth; offset <= halfWidth; offset++) {
                    int x = centerX + offset;
                    if (pavedGrounds.containsKey(ChunkPos.pack(x, z)) || !canPaintRoad(x, x, z, z)) continue;
                    boolean wet = waterDepth(x, z) > 1 && y >= groundAt(x, z);
                    BlockState full = wet ? Blocks.SPRUCE_PLANKS.defaultBlockState()
                            : formalStreetSurface(z, offset, halfWidth);
                    paveHalfStep(x, z, 2 * (y + 1) - (slab ? 1 : 0), full);
                    if (terrain.civicCrossroads()) streetWidths.put(ChunkPos.pack(x, z), 2 * halfWidth + 1);
                }
                for (int side : new int[]{-1, 1}) {
                    int edge = centerX + halfWidth * side;
                    if (pavedGrounds.containsKey(ChunkPos.pack(edge, z)) && waterDepth(edge, z) == 0) {
                        gradedShoulders.add(new int[]{edge, z, y, side});
                    }
                }
                return;
            }
            if (z % 6 == 0) addWaypoint(centerX, z, 0, 1);
            for (int dx = -halfWidth; dx <= halfWidth; dx++) {
                int x = centerX + dx;
                if (landscaped() && Math.abs(dx) == halfWidth && ascent == null && !slab
                        && waterDepth(x, z) == 0 && !pavedGrounds.containsKey(ChunkPos.pack(x, z))
                        && canPaintRoad(x, x, z, z)) {
                    Block curb = farm ? Blocks.COBBLESTONE : Blocks.POLISHED_ANDESITE;
                    earthwork(x, z, y, 4, curb.defaultBlockState());
                    markPaved(x, z, y);
                } else {
                    paveStreetCell(x, z, y, farm, ascent, slab);
                }
            }
        }

        private void paveStreetCell(int x, int z, int y, boolean farm, Direction ascent, boolean slab) {
            long key = ChunkPos.pack(x, z);
            if (pavedGrounds.containsKey(key) || !canPaintRoad(x, x, z, z)) return;
            boolean wet = waterDepth(x, z) > 1 && y >= groundAt(x, z);
            int hash = pathHash(x, z, 159);
            BlockState state;
            if (slab) {
                state = (wet ? Blocks.SPRUCE_SLAB : Blocks.STONE_BRICK_SLAB).defaultBlockState();
            } else if (ascent != null) {
                state = (wet || farm && !landscaped() ? Blocks.SPRUCE_STAIRS : Blocks.STONE_BRICK_STAIRS).defaultBlockState()
                        .setValue(StairBlock.FACING, ascent);
            } else if (wet) {
                state = Blocks.SPRUCE_PLANKS.defaultBlockState();
            } else if (terrain.repairLayout()) {
                state = formalStreetSurface(x, 0, mainStreetHalfWidth(this));
            } else if (farm && terrain.civicLayout()) {
                state = (hash < 15 ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS).defaultBlockState();
            } else if (farm) {
                state = landscaped() ? (hash < 11 ? Blocks.MOSSY_COBBLESTONE : hash < 33 ? Blocks.ANDESITE
                        : Blocks.GRAVEL).defaultBlockState()
                        : (hash < 25 ? Blocks.COARSE_DIRT : Blocks.DIRT_PATH).defaultBlockState();
            } else {
                state = (hash < 11 ? Blocks.BRICKS : hash < 22 ? Blocks.POLISHED_GRANITE : hash < 40 ? Blocks.POLISHED_ANDESITE
                        : hash < 55 ? Blocks.MUD_BRICKS : Blocks.STONE_BRICKS).defaultBlockState();
            }
            earthwork(x, z, y, 4, state);
            markPaved(x, z, y);
            if (slab) slabRoads.add(key);
            if (terrain.repairLayout()) protectWalkway(x, z, y, 3);
        }

        private RoadBridge findRoadBridge(int z1, int z2, int from, int to, IntUnaryOperator center, boolean farm) {
            Vec3i size = templatePlacer.size(MEDIEVAL_BRIDGE);
            if (size == null || size.getX() != 7 || size.getZ() != 39) return null;
            RoadBridge best = null;
            int bestScore = 0;
            for (int start = z1 + 5; start + 38 <= z2 - 5; start++) {
                int end = start + 38;
                if (farm && Math.min(Math.abs(start - gate(start < 0)), Math.abs(end - gate(end < 0))) <= 13) continue;
                int x = center.applyAsInt(start);
                if (center.applyAsInt(end) != x || !canReserve(x - 3, x + 3, start, end)) continue;
                int left = groundAt(x, start);
                int right = groundAt(x, end);
                if (Math.abs(left - right) > 7 || waterDepth(x, start) > 1 || waterDepth(x, end) > 1) continue;
                int leftReach = (start - z1 + 1) / 2;
                int rightReach = (z2 - end + 1) / 2;
                int min = Math.max(from - leftReach, to - rightReach);
                int max = Math.min(from + leftReach, to + rightReach);
                if (min > max) continue;
                int landing = Math.clamp((left + right + 1) / 2, min, max);
                if (Math.abs(landing - left) > 5 || Math.abs(landing - right) > 5) continue;
                int gap = 0;
                int score = 0;
                for (int z = start + 7; z <= end - 7; z++) {
                    int depth = landing - groundAt(x, z) + Math.max(0, waterDepth(x, z));
                    if (depth >= 7) gap++;
                    score += Math.max(0, Math.min(20, depth));
                }
                if (gap >= 8 && score > bestScore) {
                    best = new RoadBridge(x, start, end, landing);
                    bestScore = score;
                }
            }
            return best;
        }

        private void placeRoadBridge(RoadBridge bridge) {
            int x = bridge.x();
            int base = bridge.landing() - 5;
            for (int dz = 1; dz <= 37; dz++) {
                int z = bridge.z1() + dz;
                int fromEnd = Math.min(dz, 38 - dz);
                int deck = base + Math.min(8, 5 + fromEnd / 2);
                for (int dx = -3; dx <= 3; dx++) {
                    setter.clearAbove(floor.getX() + x + dx, floor.getY() + deck + 1, floor.getZ() + z);
                    markPaved(x + dx, z, deck);
                    if (fromEnd <= 3) {
                        int bed = groundAt(x + dx, z) - Math.max(0, waterDepth(x + dx, z));
                        if (bed < base) {
                            fillAtLevel(x + dx, bed, z, x + dx, base - 1, z, Blocks.COBBLESTONE.defaultBlockState());
                        }
                    }
                }
            }
            reserve(x - 3, x + 3, bridge.z1() + 1, bridge.z2() - 1);
            BlockPos anchor = floor.offset(x - 3, base, bridge.z1());
            templatePlacer.place(MEDIEVAL_BRIDGE, anchor, Rotation.NONE, bounds, RandomSource.create(anchor.asLong()));
        }

        private int roadLevel(int x, int z) {
            long key = ChunkPos.pack(x, z);
            return 2 * (pavedGrounds.getOrDefault(key, groundAt(x, z)) + 1) - (slabRoads.contains(key) ? 1 : 0);
        }

        private void paveHalfStep(int x, int z, int level, BlockState full) {
            int y = TownRoadGrades.pavementY(level);
            boolean slab = (level & 1) != 0;
            boolean wet = full.is(Blocks.SPRUCE_PLANKS);
            BlockState state = slab ? (wet ? Blocks.SPRUCE_SLAB : Blocks.STONE_BRICK_SLAB).defaultBlockState() : full;
            earthwork(x, z, y, 4, state);
            markPaved(x, z, y);
            long key = ChunkPos.pack(x, z);
            if (slab) slabRoads.add(key);
            else slabRoads.remove(key);
            if (terrain.repairLayout()) protectWalkway(x, z, y, 3);
        }

        private void protectWalkway(int x, int z, int y, int height) {
            setter.clearWalkway(floor.getX() + x, floor.getZ() + z, floor.getY() + y + 1, floor.getY() + y + height);
        }

        private void blendStreetShoulders() {
            // Keep the pavement grade fixed, then spread cuts/filled ramps out into
            // free terrain. No earthwork across a waterline or an occupied plot.
            Set<Long> blended = new HashSet<>();
            for (int[] edge : gradedShoulders) {
                int x = edge[0], z = edge[1], y = edge[2], side = edge[3];
                if (reserved[x + reserveRadius][z + reserveRadius]) continue;
                int next = x + side;
                if (!canDecorateGap(next, z) || Math.abs(groundAt(next, z) - y) <= 2) continue;
                for (int distance = 1; distance <= 9; distance++) {
                    int px = x + side * distance;
                    if (!canDecorateGap(px, z) || waterDepth(px, z) > 0) break;
                    int ground = groundAt(px, z);
                    int surface = Math.clamp(ground, y - distance, y + distance);
                    if (surface == ground) break;
                    if (!blended.add(ChunkPos.pack(px, z))) break;
                    earthwork(px, z, surface, 2, Blocks.GRASS_BLOCK.defaultBlockState());
                    reserve(px, px, z, z);
                }
            }
        }

        private void paintConnectedSideStreets() {
            Set<Long> allowed = new HashSet<>();
            plannedRoads.forEach((key, style) -> {
                int x = ChunkPos.getX(key), z = ChunkPos.getZ(key);
                if (!pavedGrounds.containsKey(key) && canPaintRoad(x, x, z, z)) allowed.add(key);
            });
            // Only grow from an existing travel surface. Disconnected strokes remain terrain.
            var queue = new ArrayDeque<Long>();
            allowed.stream().sorted().forEach(key -> {
                int x = ChunkPos.getX(key), z = ChunkPos.getZ(key);
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    if (pavedGrounds.containsKey(ChunkPos.pack(x + side.getStepX(), z + side.getStepZ()))) {
                        queue.addLast(key);
                        break;
                    }
                }
            });
            while (!queue.isEmpty()) {
                long key = queue.removeFirst();
                if (!allowed.remove(key)) continue;
                int x = ChunkPos.getX(key), z = ChunkPos.getZ(key);
                int lower = Integer.MIN_VALUE, upper = Integer.MAX_VALUE;
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    int nx = x + side.getStepX(), nz = z + side.getStepZ();
                    if (!pavedGrounds.containsKey(ChunkPos.pack(nx, nz))) continue;
                    int neighbor = roadLevel(nx, nz);
                    lower = Math.max(lower, neighbor - 1);
                    upper = Math.min(upper, neighbor + 1);
                }
                if (lower > upper || lower == Integer.MIN_VALUE) continue;
                int terrainLevel = 2 * (groundAt(x, z) + 1 + (waterDepth(x, z) > 1 ? 1 : 0));
                int level = Math.clamp(terrainLevel, lower, upper);
                BlockState full = waterDepth(x, z) > 1 && TownRoadGrades.pavementY(level) >= groundAt(x, z)
                        ? Blocks.SPRUCE_PLANKS.defaultBlockState() : pathBlock(plannedRoads.get(key), pathHash(x, z, 910));
                paveHalfStep(x, z, level, full);
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    long neighbor = ChunkPos.pack(x + side.getStepX(), z + side.getStepZ());
                    if (allowed.contains(neighbor)) queue.addLast(neighbor);
                }
            }
        }

        private void paintGradedSideStreets() {
            if (terrain.finishedRoads()) {
                paintConnectedSideStreets();
                return;
            }
            Map<Long, Integer> grades = new HashMap<>(pavedGrounds);
            plannedRoads.forEach((key, style) -> {
                int x = ChunkPos.getX(key);
                int z = ChunkPos.getZ(key);
                if (!grades.containsKey(key)) {
                    int y = (2 * groundAt(x, z) + groundAt(x - 2, z) + groundAt(x + 2, z)
                            + groundAt(x, z - 2) + groundAt(x, z + 2)) / 6;
                    grades.put(key, waterDepth(x, z) > 1 ? Math.max(groundAt(x, z), y) + 1 : y);
                }
            });
            limitStreetSteps(grades, 1);
            limitStreetSteps(grades, -1);
            for (int[] road : roadCells) {
                int x = road[0];
                int z = road[1];
                long key = ChunkPos.pack(x, z);
                PathStyle style = plannedRoads.get(key);
                if (style == null || pavedGrounds.containsKey(key)) continue;
                int y = grades.get(key);
                boolean wet = waterDepth(x, z) > 1 && y >= groundAt(x, z);
                Direction ascent = null;
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    Integer previous = grades.get(ChunkPos.pack(x - side.getStepX(), z - side.getStepZ()));
                    Integer next = grades.get(ChunkPos.pack(x + side.getStepX(), z + side.getStepZ()));
                    if (previous != null && previous == y - 1) {
                        if (ascent == null) ascent = side;
                        if (next != null && next >= y) {
                            ascent = side;
                            break;
                        }
                    }
                }
                BlockState paving = ascent != null ? roadRise(ascent, wet)
                        : wet ? Blocks.SPRUCE_PLANKS.defaultBlockState() : pathBlock(style, pathHash(x, z, 910));
                earthwork(x, z, y, 4, paving);
                pavedGrounds.put(key, y);
                if (terrain.finishedRoads() && paving.getBlock() instanceof SlabBlock) slabRoads.add(key);
            }
        }

        private void limitStreetSteps(Map<Long, Integer> grades, int direction) {
            var queue = new PriorityQueue<StreetGrade>(Comparator.comparingInt(cell -> direction * cell.y()));
            grades.forEach((key, y) -> queue.add(new StreetGrade(key, y)));
            while (!queue.isEmpty()) {
                StreetGrade cell = queue.remove();
                if (grades.get(cell.key()) != cell.y()) continue;
                int x = ChunkPos.getX(cell.key());
                int z = ChunkPos.getZ(cell.key());
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    long next = ChunkPos.pack(x + side.getStepX(), z + side.getStepZ());
                    if (pavedGrounds.containsKey(next)) continue;
                    Integer current = grades.get(next);
                    int limit = cell.y() + direction;
                    if (current == null || direction * (current - limit) <= 0) continue;
                    grades.put(next, limit);
                    queue.add(new StreetGrade(next, limit));
                }
            }
        }

        private BlockPos pavedPost(int x, int z, int radius) {
            for (int offset = 0; offset <= radius; offset++) {
                for (int px : new int[]{x + offset, x - offset}) {
                    Integer y = pavedGrounds.get(ChunkPos.pack(px, z));
                    if (y != null) return floor.offset(px, y + 1, z);
                }
            }
            return null;
        }

        private Direction pavedNeighbor(int x, int ground, int z) {
            for (int distance = 1; distance <= 3; distance++) {
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    Integer y = pavedGrounds.get(ChunkPos.pack(x + direction.getStepX() * distance,
                            z + direction.getStepZ() * distance));
                    if (y != null && Math.abs(ground - y) <= 5) return direction;
                }
            }
            return null;
        }

        private boolean roadMaskAt(int x, int z) {
            return Math.abs(x) <= reserveRadius && Math.abs(z) <= reserveRadius
                    && roadMask[x + reserveRadius][z + reserveRadius];
        }

        private boolean isRoadNear(int x, int z, int radius) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (roadMaskAt(x + dx, z + dz)) {
                        return true;
                    }
                }
            }
            return false;
        }

        private boolean insideDistrict(int x, int z, int margin) {
            return planned ? wallDistance(x, z) <= -margin : insideOrganicBase(x, z, margin);
        }

        private double wallDistance(int x, int z) {
            return terrainWallDistance(terrain, x, z);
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
            for (int x = Math.max(-reserveRadius, Math.min(x1, x2));
                 x <= Math.min(reserveRadius, Math.max(x1, x2));
                 x++) {
                for (int z = Math.max(-reserveRadius, Math.min(z1, z2));
                     z <= Math.min(reserveRadius, Math.max(z1, z2));
                     z++) {
                    if (reserved[x + reserveRadius][z + reserveRadius]
                            || roadMask[x + reserveRadius][z + reserveRadius]) {
                        return false;
                    }
                }
            }
            return true;
        }

        private void reserve(int x1, int x2, int z1, int z2) {
            for (int x = Math.max(-reserveRadius, Math.min(x1, x2));
                 x <= Math.min(reserveRadius, Math.max(x1, x2));
                 x++) {
                for (int z = Math.max(-reserveRadius, Math.min(z1, z2));
                     z <= Math.min(reserveRadius, Math.max(z1, z2));
                     z++) {
                    reserved[x + reserveRadius][z + reserveRadius] = true;
                }
            }
        }

        private boolean canPaintRoad(int x1, int x2, int z1, int z2) {
            for (int x = Math.max(-reserveRadius, Math.min(x1, x2));
                 x <= Math.min(reserveRadius, Math.max(x1, x2));
                 x++) {
                for (int z = Math.max(-reserveRadius, Math.min(z1, z2));
                     z <= Math.min(reserveRadius, Math.max(z1, z2));
                     z++) {
                    if (reserved[x + reserveRadius][z + reserveRadius]) {
                        return false;
                    }
                }
            }
            return true;
        }

        private void markRoad(int x1, int x2, int z1, int z2) {
            for (int x = Math.max(-reserveRadius, Math.min(x1, x2));
                 x <= Math.min(reserveRadius, Math.max(x1, x2));
                 x++) {
                for (int z = Math.max(-reserveRadius, Math.min(z1, z2));
                     z <= Math.min(reserveRadius, Math.max(z1, z2));
                     z++) {
                    if (!roadMask[x + reserveRadius][z + reserveRadius]) {
                        roadMask[x + reserveRadius][z + reserveRadius] = true;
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
                                || x + dx < -reserveRadius
                                || x + dx > reserveRadius
                                || z + dz < -reserveRadius
                                || z + dz > reserveRadius
                                || !roadMask[x + dx + reserveRadius]
                                [z + dz + reserveRadius]) {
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
                if (px >= -reserveRadius && px <= reserveRadius
                        && pz >= -reserveRadius && pz <= reserveRadius
                        && roadMask[px + reserveRadius][pz + reserveRadius]) {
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
            return bounds.maxX() >= floor.getX() + x1
                    && bounds.minX() <= floor.getX() + x2
                    && bounds.maxZ() >= floor.getZ() + z1
                    && bounds.minZ() <= floor.getZ() + z2;
        }

        private boolean nearChunk(int x, int z, int margin) {
            return intersectsChunk(x - margin, x + margin, z - margin, z + margin);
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
            if (x < -reserveRadius || x > reserveRadius
                    || z < -reserveRadius || z > reserveRadius) {
                return false;
            }
            int indexX = x + reserveRadius;
            int indexZ = z + reserveRadius;
            return !reserved[indexX][indexZ] && !roadMask[indexX][indexZ]
                    && !pavedGrounds.containsKey(ChunkPos.pack(x, z));
        }

        private void captureMainRoads() {
            growConnectedPavement(new TownFrontageRoutes.Cell(0, 55));
            mainRoads = connectedPavement.stream().sorted()
                    .map(key -> new TownFrontageRoutes.Cell(ChunkPos.getX(key), ChunkPos.getZ(key))).toList();
        }

        private boolean publicRoad(long key) {
            int x = ChunkPos.getX(key), z = ChunkPos.getZ(key);
            if (terrain.civicCrossroads() && Math.abs(x) <= 32 && Math.abs(z - CROSS_MARKET_Z) <= 23) {
                return pavedGrounds.containsKey(key) && (Math.abs(x) <= 4 || Math.abs(z - CROSS_MARKET_Z) <= 4
                        || Math.abs(z - CROSS_MARKET_Z) == 23);
            }
            // The square already paves both cross aisles at market level. Recognize them as well as the spine.
            return pavedGrounds.containsKey(key) && (!isMarketSquareColumn(x, z)
                    || TownFrontageRoutes.isMarketPublicAisle(x, z)
                    || terrain.civicLayout() && (Math.abs(x) <= mainStreetHalfWidth(this) || z <= 38));
        }

        private void growConnectedPavement(TownFrontageRoutes.Cell seed) {
            long start = ChunkPos.pack(seed.x(), seed.z());
            if (!publicRoad(start)) return;
            var queue = new ArrayDeque<Long>();
            queue.add(start);
            while (!queue.isEmpty()) {
                long key = queue.removeFirst();
                connectedPavement.add(key);
                int x = ChunkPos.getX(key), z = ChunkPos.getZ(key);
                int level = roadLevel(x, z);
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    int nx = x + direction.getStepX(), nz = z + direction.getStepZ();
                    long next = ChunkPos.pack(nx, nz);
                    if (publicRoad(next) && Math.abs(roadLevel(nx, nz) - level) <= 1
                            && connectedPavement.add(next)) queue.addLast(next);
                }
            }
        }

        private List<Direction> roadFacingOptions(int x, int z) {
            // Prefer the closest primary street rather than reorienting every house toward its neighbor's porch.
            int[] distances = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
            List<TownFrontageRoutes.Cell> roads = mainRoads;
            if (terrain.adaptiveLayout() && !districtPavement.isEmpty()) {
                var nearby = new ArrayList<TownFrontageRoutes.Cell>();
                for (int px = x - 43; px <= x + 43; px++) for (int pz = z - 43; pz <= z + 43; pz++) {
                    if (districtPavement.contains(ChunkPos.pack(px, pz))) nearby.add(new TownFrontageRoutes.Cell(px, pz));
                }
                if (!nearby.isEmpty()) roads = nearby;
            }
            for (var road : roads) {
                int dx = road.x() - x, dz = road.z() - z;
                int distance = Math.abs(dx) + Math.abs(dz);
                if (terrain.civicLayout() && distance > 0) {
                    if (dz < 0 && Math.abs(dx) <= -dz + 6) distances[0] = Math.min(distances[0], distance);
                    if (dz > 0 && Math.abs(dx) <= dz + 6) distances[1] = Math.min(distances[1], distance);
                    if (dx < 0 && Math.abs(dz) <= -dx + 6) distances[2] = Math.min(distances[2], distance);
                    if (dx > 0 && Math.abs(dz) <= dx + 6) distances[3] = Math.min(distances[3], distance);
                    continue;
                }
                if (dz < 0) distances[0] = Math.min(distances[0], distance + (Math.abs(dx) > -dz ? 6 : 0));
                if (dz > 0) distances[1] = Math.min(distances[1], distance + (Math.abs(dx) > dz ? 6 : 0));
                if (dx < 0) distances[2] = Math.min(distances[2], distance + (Math.abs(dz) > -dx ? 6 : 0));
                if (dx > 0) distances[3] = Math.min(distances[3], distance + (Math.abs(dz) > dx ? 6 : 0));
            }
            int nearest = Arrays.stream(distances).min().orElse(Integer.MAX_VALUE);
            if (nearest == Integer.MAX_VALUE) return List.of();
            var options = new ArrayList<TownFrontageRoutes.Face>();
            for (var face : TownFrontageRoutes.Face.values()) {
                if (distances[face.ordinal()] != Integer.MAX_VALUE
                        && (distances[face.ordinal()] - nearest <= 24
                        || terrain.civicCrossroads() && (face == TownFrontageRoutes.Face.NORTH
                        || face == TownFrontageRoutes.Face.SOUTH))) options.add(face);
            }
            options.sort(Comparator.comparingInt(face -> distances[face.ordinal()]));
            return options.stream().map(face -> Direction.valueOf(face.name())).toList();
        }

        private boolean clearEntranceEdge(Frontage entry, Direction face) {
            // Check the one exterior apron cell before the planned route starts.
            int x = entry.x() - face.getStepX(), z = entry.z() - face.getStepZ();
            long key = ChunkPos.pack(x, z);
            if (pavedGrounds.containsKey(key)) {
                return connectedPavement.contains(key) && Math.abs(roadLevel(x, z) - 2 * (entry.y() + 1)) <= 1;
            }
            return canPaintRoad(x, x, z, z) && waterDepth(x, z) == 0;
        }

        private TownFrontageRoutes.Route planFrontage(Frontage start, Direction face, int reach,
                                                       int x1, int x2, int z1, int z2) {
            return planFrontage(start, face, reach, x1, x2, z1, z2, 1);
        }

        private TownFrontageRoutes.Route planFrontage(Frontage start, Direction face, int reach,
                                                       int x1, int x2, int z1, int z2, int halfWidth) {
            return planFrontageAtLevel(new TownFrontageRoutes.Cell(start.x(), start.z()), 2 * (start.y() + 1),
                    face, reach, x1, x2, z1, z2, halfWidth);
        }

        private TownFrontageRoutes.Route planFrontageAtLevel(TownFrontageRoutes.Cell start, int level, Direction face,
                                                              int reach, int x1, int x2, int z1, int z2) {
            return planFrontageAtLevel(start, level, face, reach, x1, x2, z1, z2, 1);
        }

        private TownFrontageRoutes.Route planFrontageAtLevel(TownFrontageRoutes.Cell start, int level, Direction face,
                                                              int reach, int x1, int x2, int z1, int z2, int halfWidth) {
            return planFrontageAtLevel(start, level, face, reach, x1, x2, z1, z2, halfWidth, false);
        }

        private TownFrontageRoutes.Route planFrontageAtLevel(TownFrontageRoutes.Cell start, int level, Direction face,
                                                              int reach, int x1, int x2, int z1, int z2, int halfWidth,
                                                              boolean districtOnly) {
            boolean requireWidth = terrain.civicCrossroads() || halfWidth > 1 || districtOnly;
            TownFrontageRoutes.Face initial = face == null || !requireWidth ? null
                    : TownFrontageRoutes.Face.valueOf(face.name());
            var route = TownFrontageRoutes.find(start, level, reach, initial,
                    next -> {
                        if (face != null && (next.x() - start.x()) * face.getStepX()
                                + (next.z() - start.z()) * face.getStepZ() < 0) return null;
                        Set<Long> target = districtOnly ? districtPavement : connectedPavement;
                        return target.contains(ChunkPos.pack(next.x(), next.z())) ? roadLevel(next.x(), next.z()) : null;
                    }, next -> {
                        int x = next.x(), z = next.z();
                        return (!requireWidth || canFitFrontageWidth(next, start, face, halfWidth, x1, x2, z1, z2))
                                && Math.abs(x) <= terrain.extent() && Math.abs(z) <= terrain.extent()
                                && !(x >= x1 && x <= x2 && z >= z1 && z <= z2)
                                && (face == null || (x - start.x()) * face.getStepX() + (z - start.z()) * face.getStepZ() >= 0)
                                && canPaintRoad(x, x, z, z) && waterDepth(x, z) == 0
                                && !pavedGrounds.containsKey(ChunkPos.pack(x, z));
                    }, next -> groundAt(next.x(), next.z()));
            return districtOnly || terrain.civicCrossroads() ? fitDistrictGrade(route, terrain.largeCity() ? 12 : 6) : route;
        }

        private TownFrontageRoutes.Route planCollector(int x, int z, IntUnaryOperator bend) {
            var start = new TownFrontageRoutes.Cell(x, z);
            int side = Integer.signum(x);
            var route = TownFrontageRoutes.find(start, 2 * (groundAt(x, z) + 1), Math.abs(x) + 36,
                    side < 0 ? TownFrontageRoutes.Face.EAST : TownFrontageRoutes.Face.WEST,
                    next -> {
                        long key = ChunkPos.pack(next.x(), next.z());
                        return connectedPavement.contains(key) && waterDepth(next.x(), next.z()) == 0
                                ? roadLevel(next.x(), next.z()) : null;
                    }, next -> Math.abs(next.z() - bend.applyAsInt(next.x())) <= 5 && side * next.x() >= 0
                            && side * next.x() <= side * x && !pavedGrounds.containsKey(ChunkPos.pack(next.x(), next.z()))
                            && wallDistance(next.x(), next.z()) < -10
                            && canFitFrontageWidth(next, start, null, 2, 1, 0, 1, 0), next -> groundAt(next.x(), next.z()));
            return route != null && route.steps().size() >= 25 ? fitDistrictGrade(route, 8) : null;
        }

        private boolean terraceArea(TownFrontageRoutes.Cell cell) {
            return Math.abs(cell.x()) >= 49 && !insideCivicCourt(cell.x(), cell.z())
                    && wallDistance(cell.x(), cell.z()) < -18;
        }

        private TownFrontageRoutes.Route planTerraceLink(TerraceMouths mouths) {
            var a = mouths.a(); var b = mouths.b();
            int x = (a.x() + b.x()) / 2 + pathHash(a.x(), b.z(), 423) % 9 - 4;
            int z = (a.z() + b.z()) / 2;
            for (int nudge : new int[]{0, -4, 5}) {
                var middle = new TownFrontageRoutes.Cell(x + nudge, z);
                if (terrain.streetNetwork() ? !canPaveNetworkLane(middle)
                        : !canFitFrontageWidth(middle, middle, null, 1, 1, 0, 1, 0)) continue;
                int level = 2 * (groundAt(middle.x(), middle.z()) + 1);
                var north = terraceHalf(middle, level, a, -1);
                if (north == null) continue;
                var south = terraceHalf(middle, level, b, 1);
                if (south == null) continue;
                var joined = new ArrayList<>(north.steps().reversed());
                joined.addAll(south.steps().subList(1, south.steps().size()));
                if (joined.size() >= 14) return new TownFrontageRoutes.Route(List.copyOf(joined));
            }
            return null;
        }

        private boolean canPaveNetworkLane(TownFrontageRoutes.Cell cell) {
            return canPaveNetworkLane(cell, 1);
        }

        private boolean canPaveNetworkLane(TownFrontageRoutes.Cell cell, int width) {
            if (!canDecorateGap(cell.x(), cell.z())) return false;
            for (int dx = -width; dx <= width; dx++) for (int dz = -width; dz <= width; dz++) {
                var shoulder = new TownFrontageRoutes.Cell(cell.x() + dx, cell.z() + dz);
                long key = ChunkPos.pack(shoulder.x(), shoulder.z());
                if (!terraceArea(shoulder) || waterDepth(shoulder.x(), shoulder.z()) != 0
                        || !connectedPavement.contains(key) && !canDecorateGap(shoulder.x(), shoulder.z())) return false;
            }
            return true;
        }

        private TownFrontageRoutes.Route terraceHalf(TownFrontageRoutes.Cell mid, int level,
                                                       TownFrontageRoutes.Cell mouth, int sign) {
            boolean network = terrain.streetNetwork();
            int dzLimit = network ? Math.abs(mouth.z() - mid.z()) + 7 : 35;
            var route = TownFrontageRoutes.followTerrain(mid, level, network ? dzLimit + 28 : 46,
                    sign < 0 ? TownFrontageRoutes.Face.NORTH : TownFrontageRoutes.Face.SOUTH,
                    cell -> Math.abs(cell.x() - mouth.x()) <= 5 && Math.abs(cell.z() - mouth.z()) <= 5
                            && (cell.z() - mid.z()) * sign >= 6 && terraceArea(cell)
                            && districtPavement.contains(ChunkPos.pack(cell.x(), cell.z()))
                            && (!network || streetWidths.getOrDefault(ChunkPos.pack(cell.x(), cell.z()), 0) >= 5)
                            ? roadLevel(cell.x(), cell.z()) : null,
                    cell -> (cell.equals(mid) || (cell.z() - mid.z()) * sign > 0) && terraceArea(cell)
                            && Math.abs(cell.x() - mid.x()) <= 21 && Math.abs(cell.z() - mid.z()) <= dzLimit
                            && (network ? canPaveNetworkLane(cell) : canDecorateGap(cell.x(), cell.z())
                            && canFitFrontageWidth(cell, cell, null, 1, 1, 0, 1, 0)),
                    cell -> groundAt(cell.x(), cell.z()), cell -> {
                        double t = Math.clamp((cell.z() - mid.z()) / (double) (mouth.z() - mid.z()), 0, 1);
                        return (int) Math.abs(cell.x() - (mid.x() * (1 - t) + mouth.x() * t));
                    });
            return fitDistrictGrade(route, network ? 8 : 5);
        }

        private void commitTerraceLink(TownFrontageRoutes.Route route) {
            var steps = route.steps();
            // Leave both existing street junctions intact. Paint every new center before adding its shoulders.
            for (int radius : new int[]{0, 1}) for (int i = 1; i < steps.size() - 1; i++) {
                var step = steps.get(i);
                for (int x = step.cell().x() - radius; x <= step.cell().x() + radius; x++)
                    for (int z = step.cell().z() - radius; z <= step.cell().z() + radius; z++) {
                        if (!terraceArea(new TownFrontageRoutes.Cell(x, z)) || !canDecorateGap(x, z) || waterDepth(x, z) != 0)
                            continue;
                        paveHalfStep(x, z, step.level(), (radius == 0 ? Blocks.ANDESITE : Blocks.STONE_BRICKS).defaultBlockState());
                        long key = ChunkPos.pack(x, z);
                        connectedPavement.add(key);
                        districtPavement.add(key);
                        streetWidths.put(key, 3);
                    }
            }
        }

        private List<BlockPos> streetFootsteps(TownFrontageRoutes.Route route) {
            return route.steps().stream().map(step -> floor.offset(step.cell().x(),
                    TownRoadGrades.pavementY(step.level()) + 1, step.cell().z())).toList();
        }

        private TownFrontageRoutes.Route planVillageStreet(int x, int z, int side) {
            var start = new TownFrontageRoutes.Cell(x, z);
            if (!connectedPavement.contains(ChunkPos.pack(x, z))) return null;
            List<TownFrontageRoutes.Cell> cells = new ArrayList<>();
            cells.add(start);
            for (int d = 1; d <= 209; d++) {
                int at = x + side * d;
                long key = ChunkPos.pack(at, z);
                if (connectedPavement.contains(key)) {
                    if (cells.size() != 1) break;
                    cells.set(0, new TownFrontageRoutes.Cell(at, z));
                    continue;
                }
                var cell = new TownFrontageRoutes.Cell(at, z);
                if (!settlementStreetClear(cell, 2, false)) break;
                cells.add(cell);
            }
            while (cells.size() >= 19) {
                var end = cells.getLast();
                if (waterDepth(end.x(), end.z()) == 0) {
                    var route = gradeSettlementStreet(cells, roadLevel(cells.getFirst().x(), z), 2 * (groundAt(end.x(), z) + 1), 2);
                    if (route != null) return route;
                }
                cells.subList(Math.max(1, cells.size() - 8), cells.size()).clear();
            }
            return null;
        }

        private TownFrontageRoutes.Route planNeighborhoodCrossing(int side, int z, int reach) {
            // Start at the outer edge of the existing pavement; don't regrade a built square.
            for (int d = reach; d >= 12; d--) {
                int x = side * d;
                long key = ChunkPos.pack(x, z);
                if (!connectedPavement.contains(key) || streetWidths.getOrDefault(key, 0) < 5
                        || waterDepth(x, z) > 0 || !neighborhoodCrossingClear(x + side, z)) continue;
                var cells = new ArrayList<TownFrontageRoutes.Cell>();
                cells.add(new TownFrontageRoutes.Cell(x, z));
                int lastWet = -1, wetTotal = 0;
                for (int n = d + 1; n <= Math.min(reach, d + 154); n++) {
                    var at = new TownFrontageRoutes.Cell(side * n, z);
                    if (connectedPavement.contains(ChunkPos.pack(at.x(), z)) || !neighborhoodCrossingClear(at.x(), z)) break;
                    cells.add(at);
                    boolean wet = false;
                    for (int dz = -2; dz <= 2; dz++) wet |= waterDepth(at.x(), z + dz) > 0;
                    if (wet) {
                        lastWet = n;
                        if (++wetTotal > 64) break;
                    }
                    if (wetTotal < 3 || n - lastWet < 16 || (n - lastWet - 16) % 8 != 0) continue;
                    var route = gradeSettlementStreet(cells, roadLevel(x, z), 2 * (groundAt(at.x(), z) + 1), 2, 64);
                    if (route != null) return route;
                }
            }
            return null;
        }

        private boolean neighborhoodCrossingClear(int x, int z) {
            for (int dz = -2; dz <= 2; dz++) {
                int zz = z + dz;
                if (connectedPavement.contains(ChunkPos.pack(x, zz))) continue;
                // The court's outer pavement ends at edge + 4. Allow the one-cell seam to be joined.
                if (!canDecorateGap(x, zz) || wallDistance(x, zz) > -14
                        || Math.abs(x) < CIVIC_COURT_EDGE + 5 && insideCivicCourt(x, zz)) return false;
            }
            return true;
        }

        private TownFrontageRoutes.Route planShoreLeg(TownFrontageRoutes.Cell start, TownFrontageRoutes.Cell mouth,
                                                       int width, int reach) {
            if (isRoadNear(start.x(), start.z(), 9)) return null;
            int minX = Math.min(start.x(), mouth.x()) - 19, maxX = Math.max(start.x(), mouth.x()) + 19;
            int minZ = Math.min(start.z(), mouth.z()) - 15, maxZ = Math.max(start.z(), mouth.z()) + 15;
            var route = TownFrontageRoutes.followTerrain(start, 2 * (groundAt(start.x(), start.z()) + 1), reach,
                    null, c -> {
                        long key = ChunkPos.pack(c.x(), c.z());
                        return c.x() >= minX && c.x() <= maxX && c.z() >= minZ && c.z() <= maxZ
                                && terraceArea(c) && waterDepth(c.x(), c.z()) == 0 && districtPavement.contains(key)
                                && streetWidths.getOrDefault(key, 0) >= 2 * width + 1 ? roadLevel(c.x(), c.z()) : null;
                    }, c -> c.x() >= minX && c.x() <= maxX && c.z() >= minZ && c.z() <= maxZ
                            && canPaveNetworkLane(c, width), c -> groundAt(c.x(), c.z()),
                    c -> Math.abs((c.x() - start.x()) * (mouth.z() - start.z())
                            - (c.z() - start.z()) * (mouth.x() - start.x())) / Math.max(1, reach));
            return route != null && route.steps().size() >= 12 ? fitDistrictGrade(route, 5) : null;
        }

        private TownFrontageRoutes.Route planNeighborhoodLoop(TownFrontageRoutes.Cell mid, boolean eastWest) {
            var a = neighborhoodHalf(mid, eastWest, -1);
            if (a == null) return null;
            var b = neighborhoodHalf(mid, eastWest, 1);
            if (b == null) return null;
            var joined = new ArrayList<>(a.steps().reversed());
            joined.addAll(b.steps().subList(1, b.steps().size()));
            // A loop must reach two distinct junctions across the gap, not double back.
            var first = joined.getFirst().cell();
            var last = joined.getLast().cell();
            if (Math.abs(first.x() - last.x()) + Math.abs(first.z() - last.z()) < 24
                    || joined.size() < 27 || joined.stream().map(TownFrontageRoutes.Step::cell).distinct().count() != joined.size()) return null;
            return new TownFrontageRoutes.Route(List.copyOf(joined));
        }

        private TownFrontageRoutes.Route neighborhoodHalf(TownFrontageRoutes.Cell mid, boolean eastWest, int sign) {
            var route = TownFrontageRoutes.followTerrain(mid, 2 * (groundAt(mid.x(), mid.z()) + 1), 76,
                    eastWest ? (sign < 0 ? TownFrontageRoutes.Face.WEST : TownFrontageRoutes.Face.EAST)
                            : (sign < 0 ? TownFrontageRoutes.Face.NORTH : TownFrontageRoutes.Face.SOUTH),
                    cell -> {
                        long key = ChunkPos.pack(cell.x(), cell.z());
                        int along = eastWest ? cell.x() - mid.x() : cell.z() - mid.z();
                        return along * sign >= 9 && terraceArea(cell) && waterDepth(cell.x(), cell.z()) == 0
                                && connectedPavement.contains(key) && streetWidths.getOrDefault(key, 0) >= 5
                                ? roadLevel(cell.x(), cell.z()) : null;
                    }, cell -> {
                        int dx = cell.x() - mid.x(), dz = cell.z() - mid.z();
                        int along = (eastWest ? dx : dz) * sign, across = eastWest ? dz : dx;
                        return (cell.equals(mid) || along > 0 && along <= 63 && Math.abs(across) <= 22)
                                && canPaveNetworkLane(cell);
                    }, cell -> groundAt(cell.x(), cell.z()),
                    cell -> Math.abs(eastWest ? cell.z() - mid.z() : cell.x() - mid.x()) / 2);
            return fitDistrictGrade(route, 5);
        }

        private TownFrontageRoutes.Route planBankStreet(int side, int reach, int z) {
            List<TownFrontageRoutes.Cell> cells = new ArrayList<>();
            boolean crossed = false;
            for (int d = reach; d > 0; d--) {
                int x = side * d;
                long key = ChunkPos.pack(x, z);
                var cell = new TownFrontageRoutes.Cell(x, z);
                if (connectedPavement.contains(key)) {
                    if (cells.size() < 31 || !crossed && cells.size() < 48) return null;
                    cells.add(cell);
                    var start = cells.getFirst();
                    return gradeSettlementStreet(cells, 2 * (groundAt(start.x(), z) + 1), roadLevel(x, z), 2);
                }
                if (!settlementStreetClear(cell, 2, true)) return null;
                crossed |= waterDepth(x, z) > 0;
                cells.add(cell);
            }
            return null;
        }

        private boolean settlementStreetClear(TownFrontageRoutes.Cell cell, int width, boolean inner) {
            for (int dz = -width; dz <= width; dz++) {
                int x = cell.x(), z = cell.z() + dz;
                long key = ChunkPos.pack(x, z);
                if (connectedPavement.contains(key)) continue;
                if (!canDecorateGap(x, z) || (inner ? wallDistance(x, z) > -10 || insideCivicCourt(x, z)
                        : wallDistance(x, z) < 9 || !inRuralBelt(terrain, x, x, z, z))) return false;
            }
            return true;
        }

        private TownFrontageRoutes.Route gradeSettlementStreet(List<TownFrontageRoutes.Cell> cells, int start, int end, int width) {
            return gradeSettlementStreet(cells, start, end, width, 44);
        }

        private TownFrontageRoutes.Route gradeSettlementStreet(List<TownFrontageRoutes.Cell> cells, int start, int end,
                                                               int width, int maxWetRun) {
            if (Math.abs(start - end) >= cells.size()) return null;
            int[] natural = new int[cells.size()], water = new int[cells.size()];
            Arrays.fill(water, Integer.MIN_VALUE);
            int wetRun = 0;
            for (int i = 0; i < cells.size(); i++) {
                var at = cells.get(i);
                natural[i] = groundAt(at.x(), at.z());
                for (int dz = -width; dz <= width; dz++) if (waterDepth(at.x(), at.z() + dz) > 0) {
                    water[i] = Math.max(water[i], 2 * (nativeGroundAt(at.x(), at.z() + dz) + 2));
                }
                wetRun = water[i] == Integer.MIN_VALUE ? 0 : wetRun + 1;
                if (wetRun > maxWetRun) return null;
            }
            int[] levels = TownRoadGrades.raiseOverWater(TownRoadGrades.fitHalfStepsToLevels(start, end, natural), water);
            if (levels[0] != start || levels[levels.length - 1] != end) return null;
            var steps = new ArrayList<TownFrontageRoutes.Step>();
            for (int i = 0; i < levels.length; i++) {
                var at = cells.get(i);
                int y = TownRoadGrades.pavementY(levels[i]);
                for (int dz = -width; dz <= width; dz++) {
                    long key = ChunkPos.pack(at.x(), at.z() + dz);
                    if (connectedPavement.contains(key) && Math.abs(roadLevel(at.x(), at.z() + dz) - levels[i]) > 1) return null;
                    if (Math.abs(groundAt(at.x(), at.z() + dz) - y) > (water[i] == Integer.MIN_VALUE ? 10 : 12)) return null;
                }
                steps.add(new TownFrontageRoutes.Step(at, levels[i]));
            }
            return new TownFrontageRoutes.Route(List.copyOf(steps));
        }

        private void commitSettlementStreet(TownFrontageRoutes.Route route, int width, boolean inner) {
            for (var step : route.steps()) {
                var at = step.cell();
                boolean bridge = false;
                for (int dz = -width; dz <= width; dz++) bridge |= waterDepth(at.x(), at.z() + dz) > 0;
                for (int dz = -width; dz <= width; dz++) {
                    int x = at.x(), z = at.z() + dz;
                    long key = ChunkPos.pack(x, z);
                    if (!canDecorateGap(x, z)) continue;
                    if (bridge) paveBridgeDeck(x, z, step.level(), dz == 0, Direction.Axis.X);
                    else paveHalfStep(x, z, step.level(), Blocks.STONE_BRICKS.defaultBlockState());
                    connectedPavement.add(key);
                    if (inner) districtPavement.add(key);
                    streetWidths.put(key, 2 * width + 1);
                }
            }
        }

        private TownFrontageRoutes.Route planContourCollector(int x, int z, TownNeighborhoodStreets.Corridor guide) {
            var start = new TownFrontageRoutes.Cell(x, z);
            int side = Integer.signum(x);
            var route = TownFrontageRoutes.followTerrain(start, 2 * (groundAt(x, z) + 1), Math.abs(x) + 69,
                    side < 0 ? TownFrontageRoutes.Face.EAST : TownFrontageRoutes.Face.WEST,
                    next -> {
                        int outward = side * next.x();
                        if (outward < 0 || Math.abs(next.z() - guide.center(outward)) > 11
                                || !connectedPavement.contains(ChunkPos.pack(next.x(), next.z()))
                                || waterDepth(next.x(), next.z()) != 0) return null;
                        return roadLevel(next.x(), next.z());
                    }, next -> {
                        int outward = side * next.x();
                        return outward >= 0 && outward <= Math.abs(x) + 3
                                && Math.abs(next.z() - guide.center(outward)) <= 11
                                && wallDistance(next.x(), next.z()) < -10
                                && canFitFrontageWidth(next, start, null, 2, 1, 0, 1, 0)
                                && !pavedGrounds.containsKey(ChunkPos.pack(next.x(), next.z()));
                    }, next -> groundAt(next.x(), next.z()),
                    next -> Math.abs(next.z() - guide.center(side * next.x())));
            return route != null && route.steps().size() >= 25 ? fitDistrictGrade(route, terrain.largeCity() ? 14 : 8) : null;
        }

        private TownFrontageRoutes.Route fitDistrictGrade(TownFrontageRoutes.Route route, int maxEarthwork) {
            if (route == null || route.steps().size() < 2) return route;
            var steps = route.steps();
            int[] ground = steps.stream().mapToInt(step -> groundAt(step.cell().x(), step.cell().z())).toArray();
            int[] levels = TownRoadGrades.fitHalfStepsToLevels(steps.getFirst().level(), steps.getLast().level(), ground);
            var fitted = new ArrayList<TownFrontageRoutes.Step>(steps.size());
            for (int i = 0; i < levels.length; i++) {
                if (Math.abs(TownRoadGrades.pavementY(levels[i]) - ground[i]) > maxEarthwork) return null;
                fitted.add(new TownFrontageRoutes.Step(steps.get(i).cell(), levels[i]));
            }
            return new TownFrontageRoutes.Route(List.copyOf(fitted));
        }

        private boolean canFitFrontageWidth(TownFrontageRoutes.Cell cell, TownFrontageRoutes.Cell start,
                                            Direction face, int halfWidth, int x1, int x2, int z1, int z2) {
            for (int x = cell.x() - halfWidth; x <= cell.x() + halfWidth; x++) {
                for (int z = cell.z() - halfWidth; z <= cell.z() + halfWidth; z++) {
                    if (face != null && (x - start.x()) * face.getStepX() + (z - start.z()) * face.getStepZ() < 0) continue;
                    long key = ChunkPos.pack(x, z);
                    if (connectedPavement.contains(key)) continue;
                    if (Math.abs(x) > terrain.extent() || Math.abs(z) > terrain.extent()
                            || (x >= x1 && x <= x2 && z >= z1 && z <= z2)
                            || !canDecorateGap(x, z) || waterDepth(x, z) != 0) return false;
                }
            }
            return true;
        }

        private void commitFrontage(TownFrontageRoutes.Route route) {
            commitFrontage(route, 1);
        }

        private void commitFrontage(TownFrontageRoutes.Route route, int halfWidth) {
            commitFrontage(route, halfWidth, false);
        }

        private void commitFrontage(TownFrontageRoutes.Route route, int halfWidth, boolean collector) {
            var steps = route.steps();
            for (int i = 0; i < steps.size() - 1; i++) {
                var step = steps.get(i);
                var cell = step.cell();
                paveHalfStep(cell.x(), cell.z(), step.level(), Blocks.POLISHED_ANDESITE.defaultBlockState());
                long key = ChunkPos.pack(cell.x(), cell.z());
                connectedPavement.add(key);
                if (collector) districtPavement.add(key);
                if (terrain.civicCrossroads()) streetWidths.put(key, 2 * halfWidth + 1);
            }
            if (halfWidth > 1 || terrain.adaptiveLayout()) {
                paintFrontageShoulders(steps, halfWidth, collector);
                return;
            }
            // Widen after the entire centerline exists, so a corner cannot overwrite another grade.
            for (int i = 0; i < steps.size() - 1; i++) {
                var step = steps.get(i);
                var cell = step.cell();
                var next = steps.get(i + 1).cell();
                int dx = next.x() - cell.x(), dz = next.z() - cell.z();
                for (int side : new int[]{-1, 1}) {
                    int x = cell.x() + dz * side, z = cell.z() - dx * side;
                    if (canDecorateGap(x, z) && waterDepth(x, z) == 0) {
                        paveHalfStep(x, z, step.level(), Blocks.STONE_BRICKS.defaultBlockState());
                        connectedPavement.add(ChunkPos.pack(x, z));
                    }
                }
            }
        }

        private void paintFrontageShoulders(List<TownFrontageRoutes.Step> steps, int halfWidth, boolean collector) {
            if (steps.size() < 2) return;
            var origin = steps.getFirst().cell();
            var next = steps.get(1).cell();
            int dx = next.x() - origin.x(), dz = next.z() - origin.z();
            // Paint the nearest cross section first, including the outside of each bend.
            for (int radius = 1; radius <= halfWidth; radius++) {
                for (int i = 0; i < steps.size() - 1; i++) {
                    var step = steps.get(i);
                    for (int x = step.cell().x() - radius; x <= step.cell().x() + radius; x++) {
                        for (int z = step.cell().z() - radius; z <= step.cell().z() + radius; z++) {
                            if ((x - origin.x()) * dx + (z - origin.z()) * dz < 0 || !canDecorateGap(x, z)
                                    || waterDepth(x, z) != 0) continue;
                            paveHalfStep(x, z, step.level(), Blocks.STONE_BRICKS.defaultBlockState());
                            long key = ChunkPos.pack(x, z);
                            connectedPavement.add(key);
                            if (collector) districtPavement.add(key);
                            if (terrain.civicCrossroads()) streetWidths.put(key, 2 * halfWidth + 1);
                        }
                    }
                }
            }
        }

        private void finishEntranceLanding(Frontage entry, Direction outward) {
            long mouth = ChunkPos.pack(entry.x(), entry.z());
            if (!connectedPavement.contains(mouth)) return;
            int level = roadLevel(entry.x(), entry.z());
            Direction across = outward.getClockWise();
            // Shoulder cells must be supported, dry and unused. Never cut across an already graded lane.
            for (int offset : new int[]{-1, 1}) {
                int x = entry.x() + offset * across.getStepX(), z = entry.z() + offset * across.getStepZ();
                if (!canDecorateGap(x, z) || waterDepth(x, z) > 0
                        || Math.abs(2 * (groundAt(x, z) + 1) - level) > 8) continue;
                paveHalfStep(x, z, level, Blocks.STONE_BRICKS.defaultBlockState());
                connectedPavement.add(ChunkPos.pack(x, z));
            }
        }

        private void joinExistingOutlet(Frontage outlet) {
            int mouthX = outlet.x() - Integer.signum(outlet.x());
            if (!pavedGrounds.containsKey(ChunkPos.pack(mouthX, outlet.z()))) return;
            int mouthLevel = roadLevel(mouthX, outlet.z());
            var route = planFrontageAtLevel(new TownFrontageRoutes.Cell(outlet.x(), outlet.z()), mouthLevel,
                    null, 120, 1, 0, 1, 0);
            if (route != null) {
                commitFrontage(route);
                growConnectedPavement(new TownFrontageRoutes.Cell(outlet.x(), outlet.z()));
            }
        }

        private record DoorRoute(long key, int cost, int steps) {}

        /** Join the doorway's actual elevation to a compatible street with a walkable three-cell approach. */
        private void connectDoorFrontage(Frontage door, int reach) {
            long start = ChunkPos.pack(door.x(), door.z());
            int startHeight = 2 * (door.y() + 1);
            boolean startsOnRoad = pavedGrounds.containsKey(start);
            if (startsOnRoad && Math.abs(roadLevel(door.x(), door.z()) - startHeight) <= 1) return;
            if (!canPaintRoad(door.x(), door.x(), door.z(), door.z()) && startsOnRoad) return;
            var queue = new PriorityQueue<DoorRoute>(Comparator.comparingInt(DoorRoute::cost)
                    .thenComparingLong(DoorRoute::key));
            Map<Long, DoorRoute> best = new HashMap<>();
            Map<Long, Long> previous = new HashMap<>();
            DoorRoute source = new DoorRoute(start, 0, 0);
            best.put(start, source);
            queue.add(source);
            while (!queue.isEmpty()) {
                DoorRoute point = queue.remove();
                if (best.get(point.key()) != point) continue;
                Integer street = pavedGrounds.get(point.key());
                if (street != null && point.key() != start) {
                    int endHeight = 2 * (street + 1) - (slabRoads.contains(point.key()) ? 1 : 0);
                    if (Math.abs(endHeight - startHeight) <= point.steps()) {
                        List<Long> route = new ArrayList<>();
                        for (long key = point.key(); key != start; key = previous.get(key)) route.add(key);
                        route.add(start);
                        java.util.Collections.reverse(route);
                        paintDoorRoute(route, startHeight, endHeight);
                        return;
                    }
                    continue; // Never dig through an existing road to reach a different elevation.
                }
                if (point.steps() >= reach) continue;
                int x = ChunkPos.getX(point.key()), z = ChunkPos.getZ(point.key());
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    int px = x + dir.getStepX(), pz = z + dir.getStepZ();
                    long key = ChunkPos.pack(px, pz);
                    if (Math.abs(px) > terrain.extent() || Math.abs(pz) > terrain.extent()
                            || (!canPaintRoad(px, px, pz, pz) || waterDepth(px, pz) > 1)
                            && !pavedGrounds.containsKey(key)) continue;
                    int steps = point.steps() + 1;
                    int cut = Math.max(0, 2 * Math.abs(groundAt(px, pz) - door.y()) - steps);
                    int cost = point.cost() + 5 + Math.min(35, cut * 2)
                            + Math.min(12, 2 * Math.abs(groundAt(px, pz) - groundAt(x, z)));
                    DoorRoute old = best.get(key);
                    if (old != null && old.cost() <= cost) continue;
                    DoorRoute next = new DoorRoute(key, cost, steps);
                    best.put(key, next);
                    previous.put(key, point.key());
                    queue.add(next);
                }
                if (best.size() > 12000) break;
            }
        }

        private void paintDoorRoute(List<Long> route, int start, int end) {
            int count = route.size();
            Set<Long> centerline = new HashSet<>(route);
            for (int i = 0; i < count - 1; i++) {
                int level = TownRoadGrades.halfStepAt(start, end, i, count - 1);
                int y = Math.floorDiv(level - 1, 2);
                boolean slab = (level & 1) != 0;
                long key = route.get(i), next = route.get(i + 1);
                int x = ChunkPos.getX(key), z = ChunkPos.getZ(key);
                BlockState surface = (slab ? Blocks.STONE_BRICK_SLAB : Blocks.POLISHED_ANDESITE).defaultBlockState();
                paveHalfStep(x, z, level, Blocks.POLISHED_ANDESITE.defaultBlockState());
                int dx = ChunkPos.getX(next) - x, dz = ChunkPos.getZ(next) - z;
                for (int flank : new int[]{-1, 1}) {
                    int px = x + dz * flank, pz = z - dx * flank;
                    long shoulder = ChunkPos.pack(px, pz);
                    if (centerline.contains(shoulder) || !canDecorateGap(px, pz) || waterDepth(px, pz) > 0
                            || Math.abs(px) > terrain.extent() || Math.abs(pz) > terrain.extent()) continue;
                    earthwork(px, pz, y, 3, slab ? surface : Blocks.STONE_BRICKS.defaultBlockState());
                    markPaved(px, pz, y);
                    if (slab) slabRoads.add(shoulder);
                    // Blend one more free column into the hillside instead of leaving an exposed trench wall.
                    int tx = px + dz * flank, tz = pz - dx * flank;
                    if (Math.abs(tx) <= terrain.extent() && Math.abs(tz) <= terrain.extent()
                            && !centerline.contains(ChunkPos.pack(tx, tz)) && canDecorateGap(tx, tz)
                            && waterDepth(tx, tz) == 0 && groundAt(tx, tz) > y + 2) {
                        int lip = Math.min(y + 2, groundAt(tx, tz) - 1);
                        gradeSurface(tx, tz, lip, 2, Blocks.GRASS_BLOCK.defaultBlockState());
                    }
                }
            }
        }

        private void connectToRoad(int startX, int startZ, int maxDistance) {
            connectToRoad(startX, startZ, maxDistance, groundAt(startX, startZ));
        }

        private void connectToRoad(int startX, int startZ, int maxDistance, int startY) {
            if (terrain != null && terrain.finishedRoads()) {
                connectDoorFrontage(new Frontage(startX, startZ, startY), maxDistance);
                return;
            }
            int side = reserveRadius * 2 + 1;
            if (startX < -reserveRadius || startX > reserveRadius
                    || startZ < -reserveRadius || startZ > reserveRadius) {
                return;
            }
            int startIndex = (startX + reserveRadius) * side
                    + startZ + reserveRadius;
            Integer startRoadY = pavedGrounds.get(ChunkPos.pack(startX, startZ));
            if (roadMaskAt(startX, startZ) && (!planned || startRoadY != null && startRoadY == startY)) {
                if (!planned) {
                    paintConnector(startX, startZ, startY);
                }
                return;
            }
            if (reserved[startX + reserveRadius][startZ + reserveRadius]) {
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
            int length = 0;
            while (!queue.isEmpty() && targetX == Integer.MIN_VALUE) {
                int[] current = queue.removeFirst();
                if (current[2] >= maxDistance) {
                    continue;
                }
                for (int i = 0; i < (planned ? 4 : directions.length); i++) {
                    int[] direction = directions[i];
                    int x = current[0] + direction[0];
                    int z = current[1] + direction[1];
                    int reach = landscaped() ? terrain.extent() : CITY_CLEAR_RADIUS;
                    if (Math.abs(x) > reach || Math.abs(z) > reach) {
                        continue;
                    }
                    int mapX = x + reserveRadius;
                    int mapZ = z + reserveRadius;
                    int index = mapX * side + mapZ;
                    if (parent[index] != -1 || reserved[mapX][mapZ]
                            || expanded() && waterDepth(x, z) > 3 && !roadMask[mapX][mapZ]) {
                        continue;
                    }
                    parent[index] = (current[0] + reserveRadius) * side
                            + current[1] + reserveRadius;
                    Integer height = pavedGrounds.get(ChunkPos.pack(x, z));
                    if ((planned ? height != null : roadMask[mapX][mapZ])
                            && (!planned || Math.abs(height - startY) <= (current[2] + 1) / 2)) {
                        targetX = x;
                        targetZ = z;
                        length = current[2] + 1;
                        break;
                    }
                    if (height == null || !planned) queue.addLast(new int[]{x, z, current[2] + 1});
                }
            }
            if (targetX == Integer.MIN_VALUE) {
                return;
            }
            int cursor = (targetX + reserveRadius) * side
                    + targetZ + reserveRadius;
            int targetY = pavedGrounds.getOrDefault(ChunkPos.pack(targetX, targetZ), startY);
            List<BlockPos> path = new ArrayList<>();
            for (int step = length; step >= 0; step--) {
                int x = cursor / side - reserveRadius;
                int z = cursor % side - reserveRadius;
                int y = startY + (int) Math.round((targetY - startY) * (step / (double) length));
                path.add(new BlockPos(x, y, z));
                cursor = parent[cursor];
            }
            if (landscaped()) {
                Direction[] stairs = new Direction[path.size()];
                // Claim the centerline first. A corner's wider stamp must never cover the next row.
                for (int index = 0; index < path.size(); index++) {
                    BlockPos point = path.get(index);
                    BlockPos ahead = path.get(Math.max(0, index - 1));
                    BlockPos behind = path.get(Math.min(length, index + 1));
                    BlockPos lower = ahead.getY() < point.getY() ? ahead : behind;
                    if (lower.getY() < point.getY()) {
                        stairs[index] = Direction.getNearest(point.getX() - lower.getX(), 0,
                                point.getZ() - lower.getZ(), null);
                    }
                    paintConnectorCell(point.getX(), point.getZ(), point.getY(), stairs[index], index == length);
                }
                // Put the same rise across the full row before widening the flat corners.
                for (int index = 0; index < path.size(); index++) {
                    Direction ascent = stairs[index];
                    if (ascent == null) continue;
                    BlockPos point = path.get(index);
                    Direction across = ascent.getClockWise();
                    int half = insideDistrict(point.getX(), point.getZ(), 8) ? 2 : 1;
                    for (int offset = -half; offset <= half; offset++) {
                        BlockPos cell = point.relative(across, offset);
                        paintConnectorCell(cell.getX(), cell.getZ(), cell.getY(), ascent, false);
                    }
                }
            }
            for (BlockPos point : path) paintConnector(point.getX(), point.getZ(), point.getY());
        }

        private void paintConnector(int x, int z, int y) {
            int width = landscaped() && insideDistrict(x, z, 8) ? 2 : 1;
            for (int dx = -width; dx <= width; dx++) {
                for (int dz = -width; dz <= width; dz++) {
                    int px = x + dx;
                    int pz = z + dz;
                    if (landscaped()) {
                        paintConnectorCell(px, pz, y, null, false);
                        continue;
                    }
                    if (px < -CITY_CLEAR_RADIUS || px > CITY_CLEAR_RADIUS
                            || pz < -CITY_CLEAR_RADIUS || pz > CITY_CLEAR_RADIUS
                            || reserved[px + reserveRadius][pz + reserveRadius]) {
                        continue;
                    }
                    int hash = pathHash(px, pz, 1901);
                    BlockState paving = hash < 24
                            ? Blocks.POLISHED_ANDESITE.defaultBlockState()
                            : hash < 38
                            ? Blocks.ANDESITE.defaultBlockState()
                            : Blocks.STONE_BRICKS.defaultBlockState();
                    if (planned) {
                        if (terrain.farmApproaches() && wallDistance(px, pz) > 8) {
                            paving = waterDepth(px, pz) > 0 ? Blocks.SPRUCE_PLANKS.defaultBlockState()
                                    : hash < 27 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.DIRT_PATH.defaultBlockState();
                        }
                        if (!roadMaskAt(px, pz)) {
                            earthwork(px, pz, y, 3, paving);
                            pavedGrounds.put(ChunkPos.pack(px, pz), y);
                            roadMask[px + reserveRadius][pz + reserveRadius] = true;
                        }
                    } else {
                        clearGround(px, px, 1, 4, pz, pz);
                        setGround(px, 0, pz, paving);
                        roadMask[px + reserveRadius][pz + reserveRadius] = true;
                    }
                }
            }
        }

        private BlockState roadRise(Direction ascent, boolean wet) {
            return (wet ? Blocks.SPRUCE_STAIRS : Blocks.STONE_BRICK_STAIRS).defaultBlockState()
                    .setValue(StairBlock.FACING, ascent);
        }

        private void paintConnectorCell(int x, int z, int y, Direction ascent, boolean threshold) {
            int reach = landscaped() ? terrain.extent() : CITY_CLEAR_RADIUS;
            if (Math.abs(x) > reach || Math.abs(z) > reach
                    || reserved[x + reserveRadius][z + reserveRadius]) return;
            long key = ChunkPos.pack(x, z);
            if (!threshold && pavedGrounds.containsKey(key)) return;
            int hash = pathHash(x, z, 1901);
            BlockState state = ascent != null ? roadRise(ascent, false)
                    : insideDistrict(x, z, 8) ? (hash < 36 ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS).defaultBlockState()
                    : (hash < 25 ? Blocks.ANDESITE : Blocks.GRAVEL).defaultBlockState();
            gradeSurface(x, z, y, 3, state);
            markPaved(x, z, y);
            if (terrain.finishedRoads() && state.getBlock() instanceof SlabBlock) slabRoads.add(key);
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

        private void prepareDistrictFooting(Identifier id, Vec3i size, Rotation rotation,
                                            int x1, int z1, int top) {
            prepareDistrictFooting(id, size, rotation, Mirror.NONE, x1, z1, top);
        }

        private void prepareDistrictFooting(Identifier id, Vec3i size, Rotation rotation, Mirror mirror,
                                            int x1, int z1, int top) {
            boolean turned = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
            int width = turned ? size.getZ() : size.getX();
            int depth = turned ? size.getX() : size.getZ();
            for (int x = x1; x < x1 + width; x++) {
                for (int z = z1; z < z1 + depth; z++) {
                    int ground = groundAt(x, z);
                    int clear = Math.min(top, ground + 1);
                    if (!landscaped() || terrain.finishedEarthworks() && waterDepth(x, z) == 0
                            && !pavedGrounds.containsKey(ChunkPos.pack(x, z))) {
                        setter.clearAbove(floor.getX() + x, floor.getY() + clear, floor.getZ() + z);
                    }
                }
            }
            if (landscaped()) {
                for (BlockPos column : templatePlacer.occupiedColumns(id)) {
                    BlockPos rotated = districtLocal(column, size, rotation, mirror);
                    int x = x1 + rotated.getX();
                    int z = z1 + rotated.getZ();
                    int ground = groundAt(x, z);
                    int clear = Math.min(ground + 1, top + rotated.getY());
                    if (hasTownFoundation(x, z)) townFoundation(x, z, clear - 4);
                    setter.clearAbove(floor.getX() + x, floor.getY() + clear, floor.getZ() + z);
                    if (clear <= ground) fillAtLevel(x, clear, z, x, ground, z, Blocks.AIR.defaultBlockState());
                }
            }
            for (BlockPos foot : templatePlacer.foundation(id)) {
                BlockPos rotated = districtLocal(foot, size, rotation, mirror);
                int x = x1 + rotated.getX();
                int z = z1 + rotated.getZ();
                int floorY = top + rotated.getY();
                int ground = Math.min(nativeGroundAt(x, z), groundAt(x, z)) - waterDepth(x, z);
                int worldX = floor.getX() + x;
                int worldZ = floor.getZ() + z;
                setter.clearAbove(worldX, floor.getY() + floorY, worldZ);
                if (terrain.terraceStreets() && waterDepth(x, z) == 0) {
                    // Excavated uphill lots can still sit over a cave; check below the cut, not the old surface.
                    anchorToGround(x, Math.min(ground, floorY) - 1, z);
                }
                if (ground < floorY) {
                    BlockState support = pathHash(x, z, 910) < 18
                            ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState();
                    if (terrain.livedInTown() && !terrain.terraceStreets() && waterDepth(x, z) == 0) anchorToGround(x, ground - 1, z);
                    fillAtLevel(x, ground, z, x, floorY - 1, z, support);
                }
            }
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
                    if (planned) {
                        if (expanded()) {
                            setter.clearAbove(floor.getX() + x, floor.getY() + top, floor.getZ() + z);
                        } else {
                            fillAtLevel(x, top, z, x, Math.max(ground + 2, top + clearHeight), z,
                                    Blocks.AIR.defaultBlockState());
                        }
                        boolean corner = (x == x1 || x == x2) && (z == z1 || z == z2);
                        BlockState support = corner ? Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState()
                                : pathHash(x, z, 910) < 18 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                                : Blocks.COBBLESTONE.defaultBlockState();
                        int base = expanded() ? ground - Math.max(2, waterDepth(x, z) + 1) : ground - 2;
                        if (terrain.livedInTown() && waterDepth(x, z) == 0)
                            anchorToGround(x, Math.min(base, top - 1) - 1, z);
                        fillAtLevel(x, Math.min(base, top - 1), z, x, top - 1, z, support);
                    } else {
                        for (int y = ground + 1; y <= top + clearHeight; y++) {
                            setAtLevel(x, y, z, Blocks.AIR.defaultBlockState());
                        }
                        for (int y = ground - 2; y < top; y++) {
                            boolean corner = (x == x1 || x == x2) && (z == z1 || z == z2);
                            setAtLevel(x, y, z,
                                    corner ? Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState()
                                            : Math.floorMod(x * 13 + z * 7 + y, 5) == 0
                                            ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                                            : Blocks.COBBLESTONE.defaultBlockState());
                        }
                    }
                }
            }
        }
    }
}
