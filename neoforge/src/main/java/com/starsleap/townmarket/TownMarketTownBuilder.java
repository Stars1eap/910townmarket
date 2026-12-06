package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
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
import net.minecraft.core.Vec3i;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
    static final int TOWN_RADIUS = 125;
    static final int TOWN_NORTH_GATE = -104;
    static final int TOWN_SOUTH_GATE = 109;
    private static final int DISTRICT_RADIUS = 188;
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
    private static final Identifier CHINESE_STREET_LANTERN = templateId("imported/chinese_street_lantern");
    private static final Identifier TOWN_GATE = templateId("imported/town_gate");
    private static final Identifier MATCHED_WATCHTOWER = templateId("imported/matched_watchtower");
    private static final String WALL_PATROL = "城墙巡逻";
    private static final List<String> WINDMILLS = List.of(
            "farm_windmill", "farm_windmill_1", "farm_windmill_2", "farm_windmill_3");
    private static final List<String> FARM_TEMPLATES = List.of(
            "guild_hall", "farm_cottage_1", "farm_cottage_2", "fisher_cottage");
    private static final int FARM_GROUPS = 4;
    private static final int FIELDS_PER_GROUP = 3;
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
        buildBase(city);
        if (city.planned) {
            reserveFortifications(city);
        }
        if (city.expanded()) {
            buildHarbor(city);
            buildDistrictCenter(city);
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
            city.paintPlannedRoads();
            buildTownAmenities(city);
        }
        placeRoadJunctionPlazas(city, random);
        if (!city.expanded()) {
            placeOrganicBuildings(city, random);
        }
        connectBuildingFrontages(city);
        buildStreetFurniture(city, random);
        if (city.expanded() && city.terrain.farmApproaches()) {
            landscapeTownStreets(city, random);
        }
        buildFortifications(city);
        if (city.planned) {
            buildTownGardens(city, random);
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
        return floor.offset(0, 1, -10);
    }

    static List<Identifier> templateIds() {
        List<Identifier> ids = new ArrayList<>();
        ids.add(CENTRAL_TRADING_HALL);
        ids.add(WATCHTOWER_COTTAGE);
        ids.add(TOWN_GATE);
        ids.add(CHINESE_STREET_LANTERN);
        ids.add(MATCHED_WATCHTOWER);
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

    private static void buildHarbor(Builder city) {
        var harbor = city.terrain.harbor();
        if (harbor == null) return;
        Direction seaward = harbor.seaward();
        BlockPos shore = new BlockPos(harbor.x(), harbor.waterY() - city.floor.getY(), harbor.z());
        BlockPos first = harborPoint(shore, seaward, -14, -13);
        BlockPos last = harborPoint(shore, seaward, 35, 13);
        int minX = Math.min(first.getX(), last.getX());
        int maxX = Math.max(first.getX(), last.getX());
        int minZ = Math.min(first.getZ(), last.getZ());
        int maxZ = Math.max(first.getZ(), last.getZ());
        city.harborBounds = new BoundingBox(minX, Integer.MIN_VALUE, minZ, maxX, Integer.MAX_VALUE, maxZ);
        city.reserve(minX, maxX, minZ, maxZ);
        int deck = shore.getY() + 2;
        BlockPos approach = harborPoint(shore, seaward, -15, 0);
        int approachY = city.groundAt(approach.getX(), approach.getZ());
        city.harborDeck = deck;
        city.harborApproachY = approachY;
        for (int length = -14; length <= 25; length++) {
            int y = harborDeckY(city, length);
            int halfWidth = length >= 19 ? 8 : length < -7 ? 4 : 2;
            for (int width = -halfWidth; width <= halfWidth; width++) {
                BlockPos point = harborPoint(shore, seaward, length, width);
                int x = point.getX();
                int z = point.getZ();
                city.setter.clearAbove(city.floor.getX() + x, city.floor.getY() + y + 1, city.floor.getZ() + z);
                city.setAtLevel(x, y, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
                city.markPaved(x, z, y);
                if (Math.abs(width) == halfWidth && Math.floorMod(length + 14, 5) == 0) {
                    int bed = city.groundAt(x, z) - city.waterDepth(x, z) - 1;
                    city.fillAtLevel(x, Math.min(y - 1, bed), z, x, y + 1, z, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
                    city.setAtLevel(x, y + 2, z, length == 21 ? bannerFacing(seaward) : Blocks.LANTERN.defaultBlockState());
                }
            }
        }
        city.frontages.add(new Frontage(approach.getX(), approach.getZ(), approachY));
        BlockPos sign = harborPoint(shore, seaward, -11, 3).atY(deck + (int) Math.round((approachY - deck) * 11 / 15.0) + 1);
        city.setter.sign(city.floor.offset(sign), new String[]{"910 捕鱼码头", "鲜鱼与渔具", "栈桥尽头为泊位"});
        for (int width : new int[]{-7, 6}) {
            BlockPos barrel = harborPoint(shore, seaward, 23, width).atY(deck + 1);
            setRelative(city, barrel, Blocks.BARREL.defaultBlockState());
            setRelative(city, barrel.above(), Blocks.LANTERN.defaultBlockState());
        }
        buildMooredBoat(city, shore, seaward, 9, 24, Blocks.OAK_PLANKS.defaultBlockState());
        buildMooredBoat(city, shore, seaward, -10, 29, Blocks.DARK_OAK_PLANKS.defaultBlockState());
        if (city.terrain.farmApproaches()) {
            buildFisherCottage(city, shore, seaward);
        }
    }

    private static void buildFisherCottage(Builder city, BlockPos shore, Direction seaward) {
        Identifier id = templateId("imported/fisher_cottage");
        Vec3i size = city.templatePlacer.size(id);
        if (size == null) return;
        Direction across = seaward.getClockWise();
        for (int side : new int[]{1, -1}) {
            Direction facingPier = side > 0 ? across.getOpposite() : across;
            Rotation rotation = rotationBetween(Direction.NORTH, facingPier);
            BlockPos gangway = districtLocal(new BlockPos(8, 4, 3), size, rotation);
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
                city.reserve(x1, x2, z1, z2);
                for (BlockPos foot : city.templatePlacer.foundation(id)) {
                    BlockPos post = anchor.offset(districtLocal(foot, size, rotation));
                    int bottom = city.groundAt(post.getX(), post.getZ()) - city.waterDepth(post.getX(), post.getZ());
                    city.fillAtLevel(post.getX(), Math.min(bottom, post.getY()), post.getZ(),
                            post.getX(), post.getY(), post.getZ(), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                }
                city.templatePlacer.place(id, city.floor.offset(anchor), rotation, city.bounds,
                        RandomSource.create(city.floor.asLong() ^ anchor.asLong()));
                int pierEdge = length >= 19 ? 8 : 2;
                for (int offset = pierEdge + 1; offset < 18; offset++) {
                    for (int widthOffset = -1; widthOffset <= 1; widthOffset++) {
                        BlockPos deck = harborPoint(shore, seaward, length + widthOffset, side * offset)
                                .atY(landing.getY());
                        setRelative(city, deck, Blocks.SPRUCE_PLANKS.defaultBlockState());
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

    private static int harborDeckY(Builder city, int length) {
        return city.harborDeck + (int) Math.round((city.harborApproachY - city.harborDeck) * Math.max(0, -length / 15.0));
    }

    private static BlockPos harborPoint(BlockPos shore, Direction seaward, int length, int width) {
        return shore.relative(seaward, length).relative(seaward.getClockWise(), width);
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

    private static void buildDistrictCenter(Builder city) {
        buildMarketSquare(city);
        for (DistrictLot lot : DISTRICT_LOTS) {
            if (city.terrain.farmApproaches()) {
                if (lot.name().equals("trading_hall")) {
                    lot = new DistrictLot("guild_hall", lot.x(), lot.z(), lot.rotation(), lot.role(),
                            lot.npcX(), lot.npcY(), lot.npcZ());
                } else if (!city.insideDistrict(lot.x(), lot.z(), 7)) {
                    // Keep large landmarks inside the walls and skip the old suburban houses.
                    if (lot.role() != null) continue;
                    lot = new DistrictLot(lot.name(), lot.x() * 3 / 4, lot.z() * 3 / 5, lot.rotation(), null);
                }
            }
            placeDistrictLot(city, lot, false);
        }
        if (!city.terrain.farmApproaches()) {
            placeDistrictLot(city, new DistrictLot("medieval_bridge", 0, 183, Rotation.NONE, null), false);
        }
    }

    private static boolean isExchangeHall(String name) {
        return name.equals("trading_hall") || name.equals("guild_hall");
    }

    private static boolean placeDistrictLot(Builder city, DistrictLot lot, boolean farm) {
        Identifier id = templateId("imported/" + lot.name());
        Vec3i size = city.templatePlacer.size(id);
        if (size == null) {
            return false;
        }
        Rotation rotation = lot.rotation();
        boolean quarterTurn = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        int width = quarterTurn ? size.getZ() : size.getX();
        int depth = quarterTurn ? size.getX() : size.getZ();
        Direction front = rotation.rotate(switch (lot.name()) {
            case "bandel_tavern", "medieval_bakery", "sakura_cottage", "farm_windmill_2" -> Direction.NORTH;
            case "medieval_field_cottage", "crying_creeper_temple", "sculk_temple", "leviathan_lighthouse" -> Direction.EAST;
            case "grand_medieval_tavern", "hearth_cottage", "farm_cottage_2" -> Direction.WEST;
            default -> Direction.SOUTH;
        });
        for (int[] shift : farm ? List.of(new int[]{0, 0}) : districtLotShifts(lot)) {
            int cx = lot.x() + shift[0];
            int cz = lot.z() + shift[1];
            int x1 = cx - width / 2;
            int z1 = cz - depth / 2;
            int x2 = x1 + width - 1;
            int z2 = z1 + depth - 1;
            int top = city.sampleGround(x1, x2, z1, z2) - buriedTerrainLayers(lot.name());
            if (Math.max(Math.max(Math.abs(x1), Math.abs(x2)), Math.max(Math.abs(z1), Math.abs(z2))) > city.terrain.extent()
                    || !city.canReserve(x1 - 1, x2 + 1, z1 - 1, z2 + 1)
                    || city.terrain.farmApproaches() && !farm && !city.insideWallFootprint(x1, x2, z1, z2)
                    || farm && !city.farmSite(x1, x2, z1, z2, top, 7)
                    || !farm && !isExchangeHall(lot.name()) && !lot.name().equals("medieval_bridge")
                    && !city.buildableDistrictLot(lot, x1, x2, z1, z2, top)) {
                continue;
            }
            city.reserve(x1 - 1, x2 + 1, z1 - 1, z2 + 1);
            if (lot.name().equals("medieval_bridge")) {
                for (int x = x1; x <= x2; x++) {
                    for (int z = z1; z <= z2; z++) {
                        city.setter.clearAbove(city.floor.getX() + x, city.floor.getY() + top + 2, city.floor.getZ() + z);
                    }
                }
            } else {
                city.prepareDistrictFooting(id, size, rotation, x1, z1, top);
            }
            BlockPos anchor = city.floor.offset(x1, top, z1);
            city.templatePlacer.place(id, anchor, rotation, city.bounds,
                    RandomSource.create(city.floor.asLong() ^ anchor.asLong() ^ id.hashCode()));
            city.registerBuilding(new BoundingBox(x1, 0, z1, x2, size.getY(), z2));
            int entryGround = top + buriedTerrainLayers(lot.name());
            int entryX = front == Direction.EAST ? x2 + 2 : front == Direction.WEST ? x1 - 2 : cx;
            int entryZ = front == Direction.SOUTH ? z2 + 2 : front == Direction.NORTH ? z1 - 2 : cz;
            BlockPos door = districtDoor(lot.name());
            if (door != null) {
                BlockPos rotated = districtLocal(door, size, rotation);
                if (front.getAxis() == Direction.Axis.Z) entryX = x1 + rotated.getX();
                if (front.getAxis() == Direction.Axis.X) entryZ = z1 + rotated.getZ();
                connectDistrictDoor(city, x1, z1, top, rotated, front, entryX, entryZ, lot.name());
            }
            if (isExchangeHall(lot.name())) {
                city.setter.sign(city.floor.offset(entryX + 3, top + 1, entryZ), new String[]{lot.name().equals("guild_hall") ? "910 交易与镇务大厅" : "910 交易大厅", "阿玖在大厅内", "南侧是菜市场"});
                city.setAtLevel(entryX - 2, entryGround + 1, entryZ, ModBlocks.TOWN_NOTICE_BOARD.get().defaultBlockState());
                if (lot.name().equals("guild_hall")) {
                    city.setAtLevel(x1 + 16, top + 3, z1 + 70, ModBlocks.TOWN_NOTICE_BOARD.get().defaultBlockState());
                    city.setter.sign(anchor.offset(22, 3, 70), new String[]{"910 镇务办", "查看委托与公告", "阿玖负责交易"});
                }
            }
            Frontage entry = new Frontage(entryX, entryZ, entryGround);
            city.frontages.add(entry);
            if (farm) {
                city.connectToRoad(entry.x(), entry.z(), 52, entry.y());
            }
            if (lot.name().equals("medieval_bridge")) {
                city.frontages.add(new Frontage(cx, z1 - 2, top));
            }
            if (farm) {
                placeFarmLantern(city, entryX, entryGround, entryZ, front.getClockWise());
            } else {
                placeDistrictBanner(city, entryX, entryGround, entryZ, front);
            }
            if (lot.role() != null) {
                BlockPos post = lot.npcY() >= 0 ? anchor.offset(lot.npcX(), lot.npcY(), lot.npcZ())
                        : city.floor.offset(entryX, entryGround + 1, entryZ);
                city.setter.npcPost(lot.role(), post);
            }
            return true;
        }
        return false;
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

    private static BlockPos districtDoor(String name) {
        return switch (name) {
            case "trading_hall", "guild_hall" -> new BlockPos(19, 3, 71);
            case "farm_windmill" -> new BlockPos(14, 1, 16);
            case "farm_windmill_2" -> new BlockPos(5, 1, 3);
            case "farm_cottage_1" -> new BlockPos(17, 1, 12);
            case "farm_cottage_2" -> new BlockPos(9, 1, 23);
            case "bandel_tavern" -> new BlockPos(8, 1, 3);
            case "medieval_bakery" -> new BlockPos(5, 1, 9);
            case "medieval_residential" -> new BlockPos(13, 4, 14);
            case "barrel_cabin" -> new BlockPos(5, 2, 5);
            case "medieval_field_cottage" -> new BlockPos(17, 1, 9);
            case "sakura_cottage" -> new BlockPos(22, 5, 16);
            case "tea_house" -> new BlockPos(22, 1, 30);
            default -> null;
        };
    }

    private static BlockPos districtLocal(BlockPos pos, Vec3i size, Rotation rotation) {
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        return switch (rotation) {
            case NONE -> pos;
            case CLOCKWISE_90 -> new BlockPos(size.getZ() - z - 1, y, x);
            case CLOCKWISE_180 -> new BlockPos(size.getX() - x - 1, y, size.getZ() - z - 1);
            case COUNTERCLOCKWISE_90 -> new BlockPos(z, y, size.getX() - x - 1);
        };
    }

    private static void connectDistrictDoor(Builder city, int x1, int z1, int top, BlockPos door,
                                            Direction front, int entryX, int entryZ, String name) {
        int x = x1 + door.getX();
        int z = z1 + door.getZ();
        int steps = Math.abs(entryX - x) + Math.abs(entryZ - z);
        int start = name.equals("trading_hall") ? 5 : 2;
        for (int step = start; step <= steps; step++) {
            int px = x + front.getStepX() * step;
            int pz = z + front.getStepZ() * step;
            int y = top + Math.max(0, door.getY() - 1 - step * Math.max(1, door.getY() - 1) / Math.max(1, steps));
            city.earthwork(px, pz, y, 3, Blocks.ANDESITE.defaultBlockState());
        }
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

    static int marketSquareFloor(MarketTownHeightGrid terrain) {
        return terrain.origin().getY() + sampledGround(terrain, -24, 24, 34, 74);
    }

    private static void buildMarketSquare(Builder city) {
        city.useGroundAt(-24, 24, 34, 74);
        for (int x = -32; x <= 32; x++) {
            for (int z = 32; z <= 77; z++) {
                if (!isMarketSquareColumn(x, z)) {
                    continue;
                }
                BlockState paving = Math.abs(x) <= 4 ? Blocks.POLISHED_ANDESITE.defaultBlockState() : marketPaving(x, z);
                city.earthwork(x, z, city.elevation, 4, paving);
                city.markPaved(x, z, city.elevation);
            }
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

    private static void buildPrimaryRoadNetwork(
            Builder city,
            RandomSource random
    ) {
        int northGate = northGateZ();
        int southGate = southGateZ();
        int seed = random.nextInt();
        RandomSource branches = RandomSource.create(seed ^ 0x910910L);
        if (city.planned) {
            int north = city.gate(true);
            int south = city.gate(false);
            if (!city.terrain.farmApproaches()) {
                growConnectorRoad(city, 0, north - 30, 0, north - 9, 5, branches);
            }
            growConnectorRoad(city, 0, north + 9, 0, -63, 5, branches);
            if (!city.terrain.farmApproaches()) {
                growConnectorRoad(city, 0, south + 28, 0, south + 9, 5, branches);
            }
            growConnectorRoad(city, 0, south - 9, 0, 76, 5, branches);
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
                growConnectorRoad(city, 0, -63, laneX, -55, 4, branches);
                growConnectorRoad(city, laneX, -55, side * 33, -24, 4, branches);
                growConnectorRoad(city, side * 33, -24, side * 33, 23, 4, branches);
                growConnectorRoad(city, side * 33, 23, side * 27, 43, 4, branches);
                int[] junction = city.nearestWaypoint(side * 32, -49, 12);
                if (junction != null) {
                    growRoadBranch(city, junction[0], junction[1], side < 0 ? 3.10 : 0.10, 2, 3, branches);
                }
                growConnectorRoad(city, side * 31, 18, side * 80, 27, 3, branches);
                growConnectorRoad(city, side * 30, 71, side * 65, 82, 3, branches);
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
            city.placeStreetSquaresAndLights();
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
        if (city.planned) {
            for (Frontage frontage : city.frontages) {
                city.connectToRoad(frontage.x(), frontage.z(), city.expanded() ? 84 : 64, frontage.y());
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
        return templatePlacer(accessor, false);
    }

    static TemplatePlacer templatePlacer(ServerLevelAccessor accessor, boolean populateLoot) {
        return templatePlacer(accessor, populateLoot, Map.of());
    }

    static TemplatePlacer templatePlacer(ServerLevelAccessor accessor, boolean populateLoot,
                                         Map<Identifier, StructureTemplate> fittedTemplates) {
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
                var fitted = fittedTemplates.get(id);
                var selected = fitted == null ? manager.get(id) : java.util.Optional.of(fitted);
                return selected.map(template -> {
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
                    boolean placed = template.placeInWorld(
                            accessor,
                            adjusted,
                            adjusted,
                            settings,
                            random,
                            2
                    );
                    int civic = CIVIC_TEMPLATE_IDS.indexOf(id);
                    if (placed && populateLoot && (civic >= 0 || HOUSE_TEMPLATE_IDS.contains(id))) {
                        ResourceKey<LootTable> loot = lootTable(civic >= 0
                                ? BUILDING_LOOT.get(civic) : "chests/village/village_house");
                        for (var info : template.filterBlocks(adjusted, settings, Blocks.CHEST)) {
                            if ((info.nbt() == null || !info.nbt().contains("Items") && !info.nbt().contains("LootTable"))
                                    && accessor.getBlockEntity(info.pos()) instanceof ChestBlockEntity chest) {
                                chest.setLootTable(loot);
                                chest.setLootTableSeed(accessor.getLevel().getSeed() ^ info.pos().asLong());
                                chest.setChanged();
                            }
                        }
                    }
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
            for (int index = 0; index < TOWER_APPROACHES.length; index++) {
                BlockPos tower = compactTower(city.terrain, index);
                if (city.expanded()) {
                    buildDistrictWatchtower(city, tower, index);
                } else {
                    buildCompactWallTower(city, tower.getX(), tower.getZ(), index == 2 || index == 3);
                }
            }
            buildMainGatehouse(city, city.gate(true));
            buildMainGatehouse(city, city.gate(false));
            if (city.expanded()) buildWallPatrols(city);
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
        for (int index = 0; index < TOWER_APPROACHES.length; index++) {
            BlockPos tower = compactTower(city.terrain, index);
            if (city.expanded()) {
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
        double scale = terrain.expanded() ? 1.43 : 1.0;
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

    private static void setRelative(Builder city, BlockPos pos, BlockState state) {
        city.setAtLevel(pos.getX(), pos.getY(), pos.getZ(), state);
    }

    private static void buildWallPatrols(Builder city) {
        for (int index = 0; index < TOWER_APPROACHES.length; index++) {
            BlockPos wall = compactTower(city.terrain, index).atY(0);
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

    private static int harborWallOpening(Builder city, int x, int z) {
        if (city.harborBounds == null || !city.harborBounds.isInside(new BlockPos(x, 0, z))) return Integer.MIN_VALUE;
        var harbor = city.terrain.harbor();
        Direction seaward = harbor.seaward();
        Direction side = seaward.getClockWise();
        int dx = x - harbor.x();
        int dz = z - harbor.z();
        int length = dx * seaward.getStepX() + dz * seaward.getStepZ();
        int width = Math.abs(dx * side.getStepX() + dz * side.getStepZ());
        if (length >= 19 && width <= 13 || length >= -14 && length <= 25 && width <= (length < -7 ? 4 : 2)) {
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
        return city.groundAt(pos.getX(), pos.getZ()) + 5;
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

    private static void buildOrganicWall(Builder city) {
        if (city.planned) {
            for (int x = -city.townRadius(); x <= city.townRadius(); x++) {
                for (int z = -city.townRadius(); z <= city.townRadius(); z++) {
                    if (isTownGate(city, x, z)) {
                        continue;
                    }
                    double distance = city.wallDistance(x, z);
                    if (distance < (city.expanded() ? -6.0 : -2.5) || distance > 1.0) {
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
        int ground = city.sampleGround(-12, 12, gate - 6, gate + 6);
        int top = ground - 3;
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

    private static void buildApproachRoad(Builder city, int gate, int direction) {
        int height = city.sampleGround(-12, 12, gate - 6, gate + 6);
        int end = city.terrain.extent() - Math.abs(gate) - 2;
        List<BlockPos> lampStops = new ArrayList<>();
        for (int distance = 11; distance <= end; distance++) {
            int x = direction * (int) Math.round(7 * Math.sin((distance - 8) * 0.038)
                    * Math.min(1.0, (distance - 8) / 30.0));
            int z = gate + direction * distance;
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
        for (BlockPos stop : lampStops) {
            Direction side = Math.abs(stop.getZ() - gate) % 36 == 0 ? Direction.WEST : Direction.EAST;
            if (!placeApproachStreetLantern(city, stop, side)) {
                placeApproachStreetLantern(city, stop, side.getOpposite());
            }
        }
    }

    private static boolean placeApproachStreetLantern(Builder city, BlockPos road, Direction side) {
        for (int offset = 4; offset <= 5; offset++) {
            int x = road.getX() + side.getStepX() * offset;
            int z = road.getZ();
            if (Math.abs(city.groundAt(x, z) - road.getY()) <= 3
                    && placeStreetLantern(city, x, z, side.getOpposite())) {
                return true;
            }
        }
        return false;
    }

    private static boolean placeFarmBuilding(Builder city, String name, int gate, int direction, int side,
                                             int x, int distance, Direction towardRoad) {
        Direction front = switch (name) {
            case "farm_windmill_2" -> Direction.NORTH;
            case "farm_cottage_2" -> Direction.WEST;
            default -> Direction.SOUTH;
        };
        Rotation rotation = rotationBetween(front, towardRoad);
        for (int dx : new int[]{0, 12, -9, 24, 36}) {
            for (int dz : new int[]{0, 10, -12, 20, -22}) {
                int cx = side * (x + dx);
                int cz = gate + direction * (distance + dz);
                if (placeDistrictLot(city, new DistrictLot(name, cx, cz, rotation, null), true)) return true;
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
                BlockState soil = track || canal && border ? Blocks.COARSE_DIRT.defaultBlockState()
                        : border ? Blocks.GRASS_BLOCK.defaultBlockState()
                        : canal ? Blocks.WATER.defaultBlockState() : tilled;
                city.earthwork(x, z, top, 2, soil);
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
        return true;
    }

    private static void landscapeTownStreets(Builder city, RandomSource random) {
        List<BlockPos> lanterns = new ArrayList<>();
        List<BlockPos> gardens = new ArrayList<>();
        for (int z = city.gate(true) + 13; z < city.gate(false) - 12; z++) {
            for (int x = -145; x <= 145; x++) {
                if (!city.insideDistrict(x, z, 10) || !city.canDecorateGap(x, z) || city.waterDepth(x, z) > 0) continue;
                if (isMarketSquareColumn(x, z) || isMarketSquareColumn(x - 2, z)
                        || isMarketSquareColumn(x + 2, z) || isMarketSquareColumn(x, z - 2)
                        || isMarketSquareColumn(x, z + 2)) continue;
                int ground = city.groundAt(x, z);
                Direction road = city.pavedNeighbor(x, ground, z);
                if (road == null) continue;
                BlockPos here = new BlockPos(x, ground, z);
                if (lanterns.stream().noneMatch(lamp -> lamp.distSqr(here) < 12 * 12)
                        && placeStreetLantern(city, x, z, road)) {
                    lanterns.add(here);
                    continue;
                }
                if (pathHash(x, z, 807) < 18 && city.canReserve(x - 2, x + 2, z - 2, z + 2)
                        && gardens.stream().noneMatch(garden -> garden.distSqr(here) < 13 * 13)) {
                    city.earthwork(x, z, ground, 7, Blocks.GRASS_BLOCK.defaultBlockState());
                    buildSmallTree(city, x, z, random.nextInt(4) == 0);
                    city.setGround(x + 1, 1, z, Blocks.AZALEA.defaultBlockState());
                    city.setGround(x - 1, 1, z, flower(random).defaultBlockState());
                    city.reserve(x - 2, x + 2, z - 2, z + 2);
                    gardens.add(here);
                }
            }
        }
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

    static List<PopulationTask> populationTasks(BlockPos floor, MarketTownHeightGrid terrain, Map<String, BlockPos> posts) {
        return populationTasks(floor, terrain, posts, Map.of());
    }

    static List<PopulationTask> populationTasks(BlockPos floor, MarketTownHeightGrid terrain,
                                                 Map<String, BlockPos> posts, Map<String, List<BlockPos>> routes) {
        boolean compact = terrain != null;
        List<PopulationTask> tasks = new ArrayList<>();
        tasks.add(new PopulationTask(
                PopulationKind.VENDOR,
                posts.getOrDefault("vendor", floor.offset(0, 1, compact ? 13 : 18)),
                "",
                0,
                "",
                "townmarket910_population_vendor"
        ));
        boolean expanded = terrain != null && terrain.expanded();
        int marketY = expanded ? sampledGround(terrain, -24, 24, 34, 74) + 1 : 1;
        int[][] stalls = compact ? TOWN_STALLS : STALL_CENTERS;
        for (int index = 0; index < stalls.length; index++) {
            int[] stall = stalls[index];
            tasks.add(new PopulationTask(
                    PopulationKind.STALL,
                    floor.offset(stall[0] + (compact ? -Integer.signum(stall[0]) * 2 : 0), marketY, stall[1] + 2),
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
        int[][] homes = compact ? TOWN_HOMES : HOUSE_CENTERS;
        int familyCount = expanded ? 31 : homes.length;
        for (int family = 0; family < familyCount; family++) {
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
                        specialPositions[index] = terrainPost(terrain, -10, townGateZ(true, true) + 10);
                    } else {
                        specialPositions[index] = posts.getOrDefault(specialRoles[index],
                                terrainPost(terrain, index < 4 ? -10 - index * 2 : 10 + index, 76));
                    }
                }
            }
        }
        for (int index = 0; index < SPECIAL_NAMES.size(); index++) {
            tasks.add(new PopulationTask(
                    PopulationKind.SPECIAL,
                    specialPositions[index],
                    compact && index == 8 ? "城门值守 · 伊森" : SPECIAL_NAMES.get(index),
                    specialVariants[index],
                    specialRoles[index],
                    "townmarket910_population_special_" + (index + 1)
            ));
        }
        List<BlockPos> guardPositions = compact ? compactGuardPositions(floor, terrain, posts) : guardPositions(floor);
        List<String> roles = compact ? List.of("北门卫兵", "北门卫兵", "南门卫兵", "南门卫兵",
                "东街巡逻", "西街巡逻", "中央市场守卫", "中央市场守卫", "北郊巡逻", "南郊巡逻",
                "哨塔", "哨塔") : guardRoles();
        for (int index = 0; index < Math.min(guardPositions.size(), roles.size()); index++) {
            tasks.add(new PopulationTask(
                    PopulationKind.GUARD,
                    guardPositions.get(index),
                    "",
                    0,
                    roles.get(index),
                    "townmarket910_population_guard_" + (index + 1)
            ));
        }
        if (expanded) {
            if (terrain.farmApproaches()) {
                for (int index = 0; index < FARM_GROUPS * FIELDS_PER_GROUP; index++) {
                    BlockPos farmer = posts.get("farmer:" + index);
                    if (farmer != null) {
                        tasks.add(new PopulationTask(PopulationKind.FARMER, farmer, "", 0, "",
                                "townmarket910_population_farmer_" + (index + 1)));
                    }
                }
            }
            for (int index = 0; index < TOWER_APPROACHES.length; index++) {
                BlockPos tower = posts.get("tower:" + index);
                if (tower != null) {
                    String suffix = index == 2 ? "11" : index == 3 ? "12" : "tower_" + (index + 1);
                    tasks.add(new PopulationTask(PopulationKind.GUARD, tower, "", 0, "哨塔",
                            "townmarket910_population_guard_" + suffix));
                }
                List<BlockPos> route = routes.get("wall:" + index);
                if (route != null) {
                    tasks.add(new PopulationTask(PopulationKind.GUARD, route.getFirst(), "", 0, WALL_PATROL,
                            "townmarket910_population_wall_" + (index + 1), route));
                }
            }
        }
        tasks.sort(Comparator.comparingInt(task -> switch (task.kind()) {
            case GUARD -> 0;
            case VENDOR -> 1;
            case SPECIAL -> 2;
            case STALL -> 3;
            case FARMER -> 4;
            case FAMILY -> 5;
        }));
        return tasks;
    }

    private static List<BlockPos> compactGuardPositions(BlockPos floor, MarketTownHeightGrid terrain,
                                                        Map<String, BlockPos> posts) {
        if (terrain.expanded()) {
            int north = townGateZ(true, true);
            int south = townGateZ(true, false);
            return List.of(terrainPost(terrain, -6, north + 9), terrainPost(terrain, 6, north + 9),
                    terrainPost(terrain, -6, south - 9), terrainPost(terrain, 6, south - 9),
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

    static BlockPos findTownNpcSpawn(ServerLevel level, PopulationTask task) {
        BlockPos post = task.pos();
        if (hasSpawnRoom(level, post)) {
            return post;
        }
        if (task.kind() == PopulationKind.FARMER || task.role().equals("哨塔") || task.role().equals(WALL_PATROL)) {
            return null;
        }
        int radius = task.kind() == PopulationKind.GUARD ? 4 : 8;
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
                    for (int dy : new int[]{0, 1, -1, 2, -2, 3, -3}) {
                        BlockPos candidate = column.offset(0, dy, 0);
                        if ((surface - candidate.getY() <= 2 || dy >= 0 && task.kind() == PopulationKind.VENDOR)
                                && hasSpawnRoom(level, candidate)) {
                            return candidate;
                        }
                    }
                    BlockPos candidate = column.atY(surface);
                    if (Math.abs(surface - post.getY()) <= 10 && hasSpawnRoom(level, candidate)) {
                        return candidate;
                    }
                }
            }
        }
        return null;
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
            case STALL, FARMER -> exactlyOne(level.getEntitiesOfClass(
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
                                STALL_PROFESSIONS.get(task.variant() % STALL_PROFESSIONS.size())
                        )
                        .withLevel(2));
                vendor.setVillagerXp(20);
                vendor.setCustomName(Component.literal("910 摊主"));
                vendor.setCustomNameVisible(false);
                vendor.addTag("townmarket910_stall_vendor");
                vendor.addTag(task.tag());
                yield true;
            }
            case FARMER -> {
                BlockPos composter = task.pos().east();
                if (!level.getBlockState(composter).is(Blocks.COMPOSTER)) yield false;
                var poi = level.getPoiManager();
                if (poi.getType(composter).isEmpty()) {
                    poi.add(composter, level.registryAccess().lookupOrThrow(Registries.POINT_OF_INTEREST_TYPE)
                            .getOrThrow(PoiTypes.FARMER));
                }
                var job = poi.take(type -> type.is(PoiTypes.FARMER), (type, pos) -> pos.equals(composter), composter, 1);
                if (job.isEmpty()) yield false;
                Villager farmer = EntityTypes.VILLAGER.spawn(level, task.pos(), EntitySpawnReason.STRUCTURE);
                if (farmer == null) {
                    poi.release(composter);
                    yield false;
                }
                farmer.setPersistenceRequired();
                farmer.setPermanentlyInvulnerable(true);
                farmer.setVillagerData(farmer.getVillagerData()
                        .withProfession(level.registryAccess(), VillagerProfession.FARMER));
                farmer.setVillagerXp(1);
                farmer.refreshBrain(level);
                farmer.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(level.dimension(), composter));
                farmer.getInventory().addItem(new ItemStack(Items.WHEAT_SEEDS, 32));
                farmer.addTag("townmarket910_farmer");
                farmer.addTag(task.tag());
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
        FARMER,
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

        default void clearAbove(int x, int y, int z) {
        }

        default void npcPost(String role, BlockPos pos) {
        }

        default void npcRoute(String role, List<BlockPos> route) {
        }

        default void sign(BlockPos pos, String[] lines) {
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

    interface TemplatePlacer {
        Vec3i size(Identifier id);

        default List<BlockPos> foundation(Identifier id) {
            return List.of();
        }

        boolean place(
                Identifier id,
                BlockPos origin,
                Rotation rotation,
                BoundingBox chunkBounds,
                RandomSource random
        );
    }

    private record DistrictLot(String name, int x, int z, Rotation rotation, String role,
                               int npcX, int npcY, int npcZ) {
        DistrictLot(String name, int x, int z, Rotation rotation, String role) {
            this(name, x, z, rotation, role, 0, -1, 0);
        }
    }

    private record Frontage(int x, int z, int y) {
    }

    private static final class Builder {
        private final BlockPos floor;
        private final Setter setter;
        private final BoundingBox bounds;
        private final HeightSampler heightSampler;
        private final TemplatePlacer templatePlacer;
        private final boolean planned;
        private final MarketTownHeightGrid terrain;
        private final boolean[][] reserved =
                new boolean[RESERVE_RADIUS * 2 + 1][RESERVE_RADIUS * 2 + 1];
        private final boolean[][] roadMask =
                new boolean[RESERVE_RADIUS * 2 + 1][RESERVE_RADIUS * 2 + 1];
        private final List<int[]> roadCells = new ArrayList<>();
        private final List<BoundingBox> buildings = new ArrayList<>();
        private final List<Frontage> frontages = new ArrayList<>();
        private final List<int[]> waypoints = new ArrayList<>();
        private final Set<Long> waypointKeys = new HashSet<>();
        private final Map<Long, PathStyle> plannedRoads = new HashMap<>();
        private final Map<Long, Integer> pavedGrounds = new HashMap<>();
        private boolean flatSite;
        private BoundingBox harborBounds;
        private int harborDeck;
        private int harborApproachY;
        private int elevation;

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
        }

        private boolean expanded() {
            return terrain != null && terrain.expanded();
        }

        private int gate(boolean north) {
            return townGateZ(expanded(), north);
        }

        private int townRadius() {
            return expanded() ? DISTRICT_RADIUS : TOWN_RADIUS;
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

        private void earthwork(int x, int z, int y, int clearance, BlockState paving) {
            int ground = groundAt(x, z);
            int depth = waterDepth(x, z);
            if (planned && depth >= 2 && paving.is(Blocks.SPRUCE_PLANKS)) {
                if (Math.floorMod(x + z, 4) == 0) {
                    fillAtLevel(x, ground - depth, z, x, y - 1, z, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
                }
            } else {
                fillAtLevel(x, Math.min(ground, y) - 2, z, x, y - 1, z, Blocks.COBBLESTONE.defaultBlockState());
            }
            if (expanded()) {
                setter.clearAbove(floor.getX() + x, floor.getY() + y + 1, floor.getZ() + z);
                fillAtLevel(x, y + 1, z, x, y + clearance, z, Blocks.AIR.defaultBlockState());
            } else {
                fillAtLevel(x, y + 1, z, x, Math.max(ground + 2, y + clearance), z,
                        Blocks.AIR.defaultBlockState());
            }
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
            return wet <= (shore ? 7 : 2) && rise <= (lot.role() == null ? 18 : 14);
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
            return wet <= 1 && maxSlope <= 15;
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

        private Direction pavedNeighbor(int x, int ground, int z) {
            for (int distance = 1; distance <= 3; distance++) {
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    Integer y = pavedGrounds.get(ChunkPos.pack(x + direction.getStepX() * distance,
                            z + direction.getStepZ() * distance));
                    if (y != null && Math.abs(ground - y) <= 2) return direction;
                }
            }
            return null;
        }

        private boolean roadMaskAt(int x, int z) {
            return Math.abs(x) <= RESERVE_RADIUS && Math.abs(z) <= RESERVE_RADIUS
                    && roadMask[x + RESERVE_RADIUS][z + RESERVE_RADIUS];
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
            if (x < -RESERVE_RADIUS || x > RESERVE_RADIUS
                    || z < -RESERVE_RADIUS || z > RESERVE_RADIUS) {
                return false;
            }
            int indexX = x + RESERVE_RADIUS;
            int indexZ = z + RESERVE_RADIUS;
            return !reserved[indexX][indexZ] && !roadMask[indexX][indexZ];
        }

        private void connectToRoad(int startX, int startZ, int maxDistance) {
            connectToRoad(startX, startZ, maxDistance, groundAt(startX, startZ));
        }

        private void connectToRoad(int startX, int startZ, int maxDistance, int startY) {
            int side = RESERVE_RADIUS * 2 + 1;
            if (startX < -RESERVE_RADIUS || startX > RESERVE_RADIUS
                    || startZ < -RESERVE_RADIUS || startZ > RESERVE_RADIUS) {
                return;
            }
            int startIndex = (startX + RESERVE_RADIUS) * side
                    + startZ + RESERVE_RADIUS;
            if (roadMaskAt(startX, startZ)) {
                if (!planned) {
                    paintConnector(startX, startZ, startY);
                }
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
                    if (x < -CITY_CLEAR_RADIUS || x > CITY_CLEAR_RADIUS
                            || z < -CITY_CLEAR_RADIUS || z > CITY_CLEAR_RADIUS) {
                        continue;
                    }
                    int mapX = x + RESERVE_RADIUS;
                    int mapZ = z + RESERVE_RADIUS;
                    int index = mapX * side + mapZ;
                    if (parent[index] != -1 || reserved[mapX][mapZ]
                            || expanded() && waterDepth(x, z) > 3 && !roadMask[mapX][mapZ]) {
                        continue;
                    }
                    parent[index] = (current[0] + RESERVE_RADIUS) * side
                            + current[1] + RESERVE_RADIUS;
                    Integer height = pavedGrounds.get(ChunkPos.pack(x, z));
                    if (roadMask[mapX][mapZ]
                            && (!planned || height != null && Math.abs(height - startY) <= current[2] + 1)) {
                        targetX = x;
                        targetZ = z;
                        length = current[2] + 1;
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
            int targetY = pavedGrounds.getOrDefault(ChunkPos.pack(targetX, targetZ), startY);
            int stepsRemaining = length;
            while (cursor != startIndex) {
                int x = cursor / side - RESERVE_RADIUS;
                int z = cursor % side - RESERVE_RADIUS;
                int y = startY + (int) Math.round((targetY - startY) * (stepsRemaining / (double) length));
                paintConnector(x, z, y);
                stepsRemaining--;
                cursor = parent[cursor];
                if (cursor < 0) {
                    return;
                }
            }
            paintConnector(startX, startZ, startY);
        }

        private void paintConnector(int x, int z, int y) {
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
                    if (planned) {
                        if (terrain.farmApproaches() && wallDistance(px, pz) > 8) {
                            paving = waterDepth(px, pz) > 0 ? Blocks.SPRUCE_PLANKS.defaultBlockState()
                                    : hash < 27 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.DIRT_PATH.defaultBlockState();
                        }
                        if (!roadMaskAt(px, pz)) {
                            earthwork(px, pz, y, 3, paving);
                            pavedGrounds.put(ChunkPos.pack(px, pz), y);
                            roadMask[px + RESERVE_RADIUS][pz + RESERVE_RADIUS] = true;
                        }
                    } else {
                        clearGround(px, px, 1, 4, pz, pz);
                        setGround(px, 0, pz, paving);
                        roadMask[px + RESERVE_RADIUS][pz + RESERVE_RADIUS] = true;
                    }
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

        private void prepareDistrictFooting(Identifier id, Vec3i size, Rotation rotation,
                                            int x1, int z1, int top) {
            boolean turned = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
            int width = turned ? size.getZ() : size.getX();
            int depth = turned ? size.getX() : size.getZ();
            for (int x = x1; x < x1 + width; x++) {
                for (int z = z1; z < z1 + depth; z++) {
                    int clear = Math.max(top, groundAt(x, z) + 1);
                    setter.clearAbove(floor.getX() + x, floor.getY() + clear, floor.getZ() + z);
                }
            }
            for (BlockPos foot : templatePlacer.foundation(id)) {
                BlockPos rotated = districtLocal(foot, size, rotation);
                int x = x1 + rotated.getX();
                int z = z1 + rotated.getZ();
                int floorY = top + rotated.getY();
                int ground = groundAt(x, z) - waterDepth(x, z);
                int worldX = floor.getX() + x;
                int worldZ = floor.getZ() + z;
                setter.clearAbove(worldX, floor.getY() + floorY, worldZ);
                if (ground < floorY - 1) {
                    BlockState support = pathHash(x, z, 910) < 18
                            ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState();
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
