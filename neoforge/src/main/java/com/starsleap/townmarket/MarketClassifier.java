package com.starsleap.townmarket;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import java.util.List;
import java.util.Locale;

final class MarketClassifier {
    private MarketClassifier() {
    }

    static String classify(Item item) {
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        if (id == null) {
            return "general";
        }
        List<String> tags;
        try {
            tags = BuiltInRegistries.ITEM.wrapAsHolder(item).tags()
                    .map(TagKey::location)
                    .map(Identifier::toString)
                    .map(value -> value.toLowerCase(Locale.ROOT))
                    .toList();
        } catch (RuntimeException ignored) {
            tags = List.of();
        }

        String namespace = id.getNamespace().toLowerCase(Locale.ROOT);
        String path = id.getPath().toLowerCase(Locale.ROOT);

        if (namespace.equals("resourcefulbees")) {
            if (containsAny(path, "centrifuge", "breeder", "processor",
                    "machine", "incubator", "apiary", "hive", "bee_house")) {
                return "technology";
            }
            return "beekeeping";
        }
        if (namespace.equals("ae2")
                || namespace.startsWith("ae2")
                || namespace.startsWith("sophisticated")
                || namespace.equals("travelersbackpack")) {
            return "technology";
        }
        if (isUtilityStation(path)) {
            return "general";
        }
        if (path.endsWith("_egg") && !path.equals("egg")) {
            return "furniture";
        }
        if (contains(namespace, "furnitur", "handcrafted", "beautify", "decor")
                || path.contains("carpet")
                || path.contains("rug")
                || hasAnyToken(path, "chair", "table", "cabinet", "drawer", "sofa",
                "couch", "nightstand", "wardrobe", "bookshelf", "bench", "stool",
                "desk", "shelf")) {
            return "furniture";
        }
        if (isEquipmentPath(path)) {
            return "equipment";
        }
        if (isFishPath(path)) {
            return "fish";
        }
        if (isFoodPath(path)) {
            return "food";
        }
        if (isMaterialPath(path)) {
            return "materials";
        }
        if (isBuildingPath(path)) {
            return "building";
        }
        if (matches(tags, "storage", "networks", "energy", "circuits", "processors")) {
            return "technology";
        }
        if (matches(tags, "furniture", "chairs", "tables", "cabinets", "sofas")) {
            return "furniture";
        }
        if (matches(tags, "tools", "swords", "pickaxes", "shovels", "hoes",
                "armor", "helmets", "chestplates", "leggings", "boots", "weapons")) {
            return "equipment";
        }
        if (matches(tags, "fishes", "fish", "raw_fishes", "cooked_fishes")) {
            return "fish";
        }
        if (matches(tags, "foods", "crops", "seeds", "fruits", "vegetables",
                "animal_foods", "meat", "cooked_meat")) {
            return "food";
        }
        if (matches(tags, "ores", "raw_materials", "ingots", "nuggets", "gems",
                "dusts", "minerals", "metals")) {
            return "materials";
        }
        if (matches(tags, "logs", "planks", "stairs", "slabs", "walls",
                "fences", "doors", "trapdoors", "glass", "bricks", "concrete",
                "terracotta", "wool", "building", "decorative_blocks")) {
            return "building";
        }
        return switch (TownMarketMod.categoryOf(id.toString())) {
            case "fish" -> "fish";
            case "seeds", "crops", "food", "farming", "prepared_food",
                    "animals", "products" -> "food";
            case "architecture", "blocks", "wood" -> "building";
            case "ores" -> "materials";
            case "furnishing" -> "furniture";
            case "ae2_processing", "ae2_network", "ae2_automation", "storage" -> "technology";
            case "tools", "module_tools", "weapons", "wardrobe" -> "equipment";
            case "beekeeping" -> "beekeeping";
            default -> "general";
        };
    }

    private static boolean isEquipmentPath(String path) {
        return containsAny(path, "sword", "pickaxe", "shovel", "hoe",
                "knife", "dagger", "spear", "scythe", "hammer", "helmet",
                "chestplate", "leggings", "boots", "multitool", "elytra", "shield",
                "crossbow", "trident", "mace", "fishing_rod", "shears", "armor")
                || path.endsWith("axe")
                || path.equals("bow")
                || path.endsWith("_bow");
    }

    private static boolean isFishPath(String path) {
        return hasAnyToken(path, "fish", "cod", "salmon", "tuna", "trout", "bass",
                "carp", "eel", "shark", "anchovy", "arapaima", "mussel", "clam",
                "shrimp", "lobster", "crab", "squid");
    }

    private static boolean isFoodPath(String path) {
        return containsAny(path, "seed", "crop", "food", "bread", "stew", "soup",
                "pie", "meal", "cooked_", "egg", "milk", "cheese");
    }

    private static boolean isMaterialPath(String path) {
        return path.endsWith("_ore")
                || path.contains("_ore_")
                || path.startsWith("raw_")
                || path.endsWith("_raw")
                || path.endsWith("_ingot")
                || path.endsWith("_nugget")
                || path.endsWith("_gem")
                || path.endsWith("_dust")
                || path.endsWith("_crystal")
                || path.endsWith("_shard")
                || inPath(path, "diamond", "emerald", "redstone", "coal",
                "charcoal", "lapis_lazuli", "quartz", "amethyst", "netherite_scrap",
                "ancient_debris", "echo_shard");
    }

    private static boolean isBuildingPath(String path) {
        return containsAny(path, "log", "planks", "stone", "brick", "glass",
                "stairs", "slab", "wall", "fence", "door", "roof", "window",
                "cobble", "terracotta", "concrete", "wool", "grate", "bars",
                "block", "dirt", "sand", "gravel", "clay", "snow", "ice",
                "soil", "mud", "thatch", "peat", "sapling")
                || path.equals("mangrove_propagule");
    }

    private static boolean isUtilityStation(String path) {
        return inPath(path,
                "crafting_table", "smithing_table", "cartography_table",
                "fletching_table", "loom", "stonecutter", "grindstone",
                "anvil", "enchanting_table", "brewing_stand");
    }

    private static boolean inPath(String path, String... values) {
        for (String value : values) {
            if (path.equals(value)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matches(List<String> tags, String... needles) {
        for (String tag : tags) {
            for (String needle : needles) {
                if (tag.contains(needle)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean contains(String value, String... needles) {
        for (String needle : needles) {
            if (value.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsAny(String value, String... needles) {
        return contains(value, needles);
    }

    private static boolean hasAnyToken(String path, String... tokens) {
        for (String token : tokens) {
            if (path.equals(token)
                    || path.startsWith(token + "_")
                    || path.endsWith("_" + token)
                    || path.contains("_" + token + "_")) {
                return true;
            }
        }
        return false;
    }
}
