package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;

import java.util.List;

/** The r10 catalogue is deterministic. Adding a packaged structure requires a placement and access review. */
final class TownBlueprintCatalog {
    static final List<Identifier> IDS = List.of(
            "civic/barracks",
            "civic/chapel",
            "civic/granary",
            "civic/inn",
            "civic/smithy",
            "civic/warehouse",
            "house/blue_cottage",
            "house/brick_tower",
            "house/cherry_double_gable",
            "house/courtyard_house",
            "house/farm_cottage",
            "house/sandstone_longhouse",
            "house/stone_keep",
            "house/sunset_manor",
            "house/tall_painted_house",
            "house/timber_loft",
            "house/weaver_house",
            "house/white_gable",
            "imported/airship_short_wing",
            "imported/airship_station_tower",
            "imported/azure_cherry_manor",
            "imported/azure_house",
            "imported/bandel_tavern",
            "imported/barrel_cabin",
            "imported/cattle_barn",
            "imported/cherry_farmhouse",
            "imported/cherry_park_tree",
            "imported/cherry_pond",
            "imported/chinese_street_lantern",
            "imported/civic_exchange",
            "imported/crying_creeper_temple",
            "imported/dragon_watchtower",
            "imported/earth_tree_statue",
            "imported/farm_cottage_1",
            "imported/farm_cottage_2",
            "imported/farm_windmill",
            "imported/farm_windmill_1",
            "imported/farm_windmill_2",
            "imported/farm_windmill_3",
            "imported/fisher_cottage",
            "imported/flower_ship",
            "imported/grand_guild_warehouse",
            "imported/grand_medieval_tavern",
            "imported/guild_hall",
            "imported/harbor_lighthouse",
            "imported/hearth_cottage",
            "imported/jungle_pavilion",
            "imported/leviathan_lighthouse",
            "imported/matched_watchtower",
            "imported/medieval_bakery",
            "imported/medieval_bridge",
            "imported/medieval_field_cottage",
            "imported/medieval_grand_warehouse",
            "imported/medieval_residential",
            "imported/oak_wall_watchtower",
            "imported/oak_watchtower",
            "imported/sakura_cottage",
            "imported/sculk_temple",
            "imported/stone_brick_clocktower",
            "imported/strawberry_cottage",
            "imported/tea_house",
            "imported/town_gate",
            "imported/town_hall",
            "imported/trading_hall",
            "imported/warehouse_forge",
            "imported/watchtower_cottage",
            "market/canopy",
            "market/fountain",
            "market/stall_blue",
            "market/stall_green",
            "market/stall_red",
            "market/stall_yellow"
    ).stream().map(path -> Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, path)).toList();

    private TownBlueprintCatalog() {}

    static String name(Identifier id) {
        return id.getPath().substring(id.getPath().lastIndexOf('/') + 1);
    }

    static boolean residence(Identifier id) {
        return id.getPath().startsWith("house/") || switch (name(id)) {
            case "azure_house", "azure_cherry_manor", "barrel_cabin", "cherry_farmhouse", "farm_cottage_1",
                    "farm_cottage_2", "fisher_cottage", "hearth_cottage", "medieval_field_cottage",
                    "medieval_residential", "sakura_cottage", "strawberry_cottage" -> true;
            default -> false;
        };
    }

    /** In original NBT coordinates. Some doors open inward; direction here points to the street. */
    static TownMarketTownBuilder.BlueprintOutlet outlet(String name, boolean openCity) {
        return openCity && name.equals("azure_house") ? at(23, 3, 60, Direction.SOUTH) : outlet(name);
    }

    static TownMarketTownBuilder.BlueprintOutlet outlet(String name) {
        return switch (name) {
            case "barracks" -> at(10, 2, 15, Direction.SOUTH);
            case "chapel" -> at(8, 2, 19, Direction.SOUTH);
            case "granary", "smithy" -> at(9, 2, 13, Direction.SOUTH);
            case "inn", "warehouse" -> at(10, 2, 15, Direction.SOUTH);
            case "blue_cottage", "white_gable" -> at(7, 2, 11, Direction.SOUTH);
            case "brick_tower", "weaver_house" -> at(6, 2, 13, Direction.SOUTH);
            case "cherry_double_gable" -> at(8, 2, 11, Direction.SOUTH);
            case "courtyard_house" -> at(8, 2, 13, Direction.SOUTH);
            case "farm_cottage", "sandstone_longhouse" -> at(9, 2, 11, Direction.SOUTH);
            case "stone_keep", "tall_painted_house" -> at(6, 2, 15, Direction.SOUTH);
            case "sunset_manor" -> at(9, 2, 13, Direction.SOUTH);
            case "timber_loft" -> at(7, 2, 13, Direction.SOUTH);
            case "airship_station_tower" -> at(11, 1, 20, Direction.WEST);
            case "azure_cherry_manor" -> at(15, 2, 20, Direction.SOUTH);
            case "azure_house" -> at(19, 51, 21, Direction.NORTH);
            case "bandel_tavern" -> at(8, 1, 3, Direction.NORTH);
            case "cattle_barn" -> at(66, 1, 28, Direction.EAST);
            case "cherry_farmhouse" -> at(4, 1, 5, Direction.WEST);
            case "crying_creeper_temple" -> at(25, 4, 13, Direction.EAST);
            case "dragon_watchtower" -> at(13, 1, 6, Direction.NORTH);
            case "earth_tree_statue" -> at(6, 1, 12, Direction.SOUTH);
            case "farm_cottage_1" -> at(17, 1, 12, Direction.SOUTH);
            case "farm_cottage_2" -> at(9, 1, 23, Direction.WEST);
            case "farm_windmill" -> at(14, 1, 16, Direction.SOUTH);
            case "farm_windmill_2" -> at(5, 1, 3, Direction.NORTH);
            case "farm_windmill_3" -> at(11, 1, 7, Direction.EAST);
            case "fisher_cottage" -> at(19, 5, 20, Direction.EAST);
            case "flower_ship" -> at(46, 12, 16, Direction.EAST);
            case "grand_guild_warehouse" -> at(18, 1, 29, Direction.EAST);
            case "grand_medieval_tavern" -> at(7, 1, 42, Direction.WEST);
            case "guild_hall", "trading_hall" -> at(19, 3, 71, Direction.SOUTH);
            case "harbor_lighthouse" -> at(4, 2, 3, Direction.WEST);
            case "hearth_cottage" -> at(12, 4, 20, Direction.WEST);
            case "jungle_pavilion" -> at(9, 2, 6, Direction.EAST);
            case "leviathan_lighthouse" -> at(26, 2, 27, Direction.EAST);
            case "medieval_field_cottage" -> at(17, 1, 9, Direction.EAST);
            case "medieval_grand_warehouse" -> at(5, 1, 13, Direction.WEST);
            case "medieval_residential" -> at(13, 4, 14, Direction.SOUTH);
            case "oak_watchtower" -> at(2, 1, 4, Direction.WEST);
            case "sculk_temple" -> at(15, 6, 24, Direction.WEST);
            case "stone_brick_clocktower" -> at(14, 1, 24, Direction.SOUTH);
            case "strawberry_cottage" -> at(13, 1, 9, Direction.EAST);
            case "tea_house" -> at(22, 1, 30, Direction.SOUTH);
            case "warehouse_forge" -> at(16, 1, 21, Direction.SOUTH);
            // Open landscape edges and structures with dedicated placement do not have a ground door.
            default -> TownMarketTownBuilder.r5DistrictOutlet(name);
        };
    }

    private static TownMarketTownBuilder.BlueprintOutlet at(int x, int y, int z, Direction outward) {
        return new TownMarketTownBuilder.BlueprintOutlet(new BlockPos(x, y, z), outward);
    }
}
