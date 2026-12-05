package com.starsleap.townmarket;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;
import java.util.Set;

final class MarketPolicy {
    private static final Set<String> GENERAL_GOODS = Set.of(
            "ender_pearl", "blaze_rod", "blaze_powder", "ghast_tear",
            "slime_ball", "gunpowder", "bone", "bone_meal", "string",
            "feather", "leather", "rabbit_hide", "ink_sac", "glow_ink_sac",
            "nautilus_shell", "shulker_shell",
            "chorus_fruit", "popped_chorus_fruit", "honeycomb",
            "flint", "glass_bottle",
            "dragon_breath", "ender_eye", "magma_cream"
    );
    private static final Set<String> HIGH_VALUE_CONTRIBUTION = Set.of(
            "diamond",
            "diamond_block",
            "emerald",
            "emerald_block",
            "netherite_scrap",
            "netherite_ingot",
            "netherite_block",
            "ancient_debris",
            "nether_star",
            "dragon_egg",
            "dragon_breath",
            "shulker_shell",
            "echo_shard",
            "heart_of_the_sea",
            "ender_eye",
            "ender_pearl",
            "blaze_rod",
            "ghast_tear",
            "nautilus_shell",
            "gold_block",
            "gold_ingot",
            "lapis_lazuli",
            "amethyst_shard",
            "redstone_block"
    );

    private MarketPolicy() {
    }

    static boolean isListed(String itemId) {
        Identifier id = Identifier.tryParse(itemId);
        if (id == null) {
            return false;
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        if (item == null) {
            return false;
        }

        ItemStack stack = item.getDefaultInstance();
        String namespace = id.getNamespace().toLowerCase(Locale.ROOT);
        String path = id.getPath().toLowerCase(Locale.ROOT);
        String category = MarketClassifier.classify(item);
        boolean stackableMaterial = stack.getMaxStackSize() > 1 && stack.getMaxDamage() <= 0;

        if (path.contains("creative_")
                || isVanillaDisplayOrUtility(path)
                || isToolOrCombat(namespace, path)
                || isFinishedDevice(namespace, path)
                || isCraftedBuildingPart(path)) {
            return false;
        }
        if (isLateResource(path)) {
            return stackableMaterial;
        }

        return switch (category) {
            case "building" -> stackableMaterial && isRawBuildingMaterial(path);
            case "materials" -> stackableMaterial && isBasicMaterial(path);
            case "fish" -> stackableMaterial && isFishIngredient(path);
            case "food", "beekeeping" -> stackableMaterial && isFoodProduct(path);
            case "furniture" -> stackableMaterial;
            case "general" -> stackableMaterial && isGeneralGood(path);
            default -> false;
        };
    }

    static boolean isStarterItem(String itemId) {
        Identifier id = Identifier.tryParse(itemId);
        if (id == null) {
            return false;
        }
        String path = id.getPath().toLowerCase(Locale.ROOT);
        return path.endsWith("_log")
                || path.endsWith("_stem")
                || path.endsWith("_planks")
                || path.equals("cobblestone")
                || path.equals("stone")
                || path.equals("dirt")
                || path.equals("grass_block")
                || path.equals("sand")
                || path.equals("red_sand")
                || path.equals("gravel")
                || path.equals("clay")
                || path.equals("glass")
                || path.endsWith("_sapling")
                || path.equals("mangrove_propagule")
                || path.endsWith("_glass")
                || path.equals("bricks")
                || path.endsWith("_wool")
                || path.equals("coal")
                || path.equals("charcoal")
                || path.equals("raw_iron")
                || path.equals("raw_copper")
                || path.equals("iron_ingot")
                || path.equals("copper_ingot")
                || path.equals("cod")
                || path.equals("salmon")
                || path.equals("wheat")
                || path.equals("wheat_seeds")
                || path.equals("carrot")
                || path.equals("potato")
                || path.equals("beetroot")
                || path.equals("apple")
                || path.equals("stick")
                || path.equals("string")
                || path.equals("leather")
                || path.equals("feather")
                || path.equals("bone")
                || path.equals("flint");
    }

    static boolean isSellable(String itemId) {
        Identifier id = Identifier.tryParse(itemId);
        if (id == null || !isListed(itemId)) {
            return false;
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        if (item == null) {
            return false;
        }
        String path = id.getPath().toLowerCase(Locale.ROOT);
        if (isCraftedBuildingPart(path)
                || path.endsWith("_nugget")
                || path.startsWith("raw_")
                || (path.endsWith("_block") && isBasicMaterial(path))
                || path.equals("charcoal")
                || isCraftedMaterialDerivative(path)) {
            return false;
        }
        String category = MarketClassifier.classify(item);
        return switch (category) {
            case "building" -> isRawBuildingMaterial(path);
            case "materials" -> isSellableMineral(path);
            case "fish" -> isFishIngredient(path);
            case "food", "beekeeping" -> isRawFoodProduct(path);
            case "general" -> isGeneralGood(path);
            default -> false;
        };
    }

    static boolean isVendorContributionItem(String itemId) {
        Identifier id = Identifier.tryParse(itemId);
        if (id == null || !isListed(itemId)) {
            return false;
        }
        String path = id.getPath().toLowerCase(Locale.ROOT);
        return HIGH_VALUE_CONTRIBUTION.contains(path)
                || path.endsWith("_star")
                || path.endsWith("_artifact");
    }

    static boolean isFortuneSensitiveOre(String itemId) {
        Identifier id = Identifier.tryParse(itemId);
        if (id == null) {
            return false;
        }
        String path = id.getPath().toLowerCase(Locale.ROOT);
        return path.endsWith("_ore")
                || path.equals("ancient_debris");
    }

    static boolean isUnrefinedMineral(String itemId) {
        Identifier id = Identifier.tryParse(itemId);
        if (id == null) {
            return false;
        }
        String path = id.getPath().toLowerCase(Locale.ROOT);
        return isFortuneSensitiveOre(itemId)
                || path.startsWith("raw_")
                || path.endsWith("_nugget");
    }

    private static boolean isCraftedMaterialDerivative(String path) {
        return path.equals("bone_meal")
                || path.equals("blaze_powder")
                || path.equals("magma_cream")
                || path.equals("ender_eye")
                || path.equals("popped_chorus_fruit")
                || path.equals("glass_bottle")
                || path.equals("paper");
    }

    private static boolean isCraftedBuildingPart(String path) {
        return containsAny(
                path,
                "_planks",
                "_stairs",
                "_slab",
                "_fence",
                "_wall",
                "_door",
                "_trapdoor",
                "_button",
                "_pressure_plate",
                "_sign",
                "_boat",
                "_polished_",
                "polished_",
                "chiseled_",
                "cut_",
                "smooth_",
                "_bricks",
                "bricks",
                "_tiles",
                "tiles",
                "glass_pane",
                "bookshelf",
                "crafting_table",
                "chest",
                "barrel",
                "ladder",
                "scaffolding"
        );
    }

    private static boolean isRawBuildingMaterial(String path) {
        return path.endsWith("_log")
                || path.endsWith("_wood")
                || path.equals("cobblestone")
                || path.equals("dirt")
                || path.equals("grass_block")
                || path.equals("sand")
                || path.equals("red_sand")
                || path.equals("gravel")
                || path.equals("clay")
                || path.equals("deepslate")
                || path.equals("cobbled_deepslate")
                || path.equals("tuff")
                || path.equals("andesite")
                || path.equals("diorite")
                || path.equals("granite")
                || path.equals("calcite")
                || path.equals("basalt")
                || path.equals("blackstone")
                || path.equals("netherrack")
                || path.equals("soul_sand")
                || path.equals("soul_soil")
                || path.equals("end_stone")
                || path.equals("moss_block")
                || path.equals("mud")
                || path.endsWith("_sapling")
                || path.equals("mangrove_propagule");
    }

    private static boolean isRawFoodProduct(String path) {
        if (containsAny(path, "cake", "cookie", "pie", "stew", "soup",
                "sandwich", "burger", "pizza", "salad", "juice", "wine",
                "tea", "coffee", "candy", "chocolate", "dough", "cooked_",
                "bread", "toast", "jam", "syrup")) {
            return false;
        }
        return isFoodProduct(path);
    }

    private static boolean isSellableMineral(String path) {
        return (isBasicMaterial(path) || isLateResource(path))
                && !path.startsWith("raw_")
                && !path.endsWith("_nugget")
                && !path.endsWith("_ore");
    }

    private static boolean isBasicMaterial(String path) {
        return containsAny(path, "raw_", "_ore", "ingot", "nugget", "gem",
                "diamond", "emerald", "redstone", "lapis", "coal", "charcoal",
                "quartz", "amethyst", "dust", "crystal", "shard", "scrap",
                "ancient_debris");
    }

    private static boolean isFishIngredient(String path) {
        if (containsAny(path, "rod", "hook", "bobber", "line", "bait", "tackle")) {
            return false;
        }
        return containsAny(path, "fish", "cod", "salmon", "tuna", "trout",
                "bass", "carp", "eel", "shark", "anchovy", "arapaima",
                "mussel", "clam", "shrimp", "lobster", "crab", "squid");
    }

    private static boolean isFoodProduct(String path) {
        if (containsAny(path, "cake", "cookie", "pie", "stew", "soup", "meal",
                "sandwich", "burger", "pizza", "salad", "juice", "wine", "tea",
                "coffee", "candy", "chocolate")) {
            return false;
        }
        return containsAny(path, "seed", "crop", "raw_", "cooked_",
                "meat", "fish", "egg", "milk", "cheese", "honey", "comb",
                "wax", "grain", "flour", "dough", "fruit", "berry",
                "mushroom", "vegetable", "wheat", "barley", "rice", "oat",
                "corn", "potato", "carrot", "beetroot", "tomato", "onion",
                "cabbage", "lettuce", "pumpkin", "melon", "apple", "beef",
                "pork", "chicken", "mutton", "rabbit", "wart");
    }

    private static boolean isGeneralGood(String path) {
        for (String good : GENERAL_GOODS) {
            if (path.equals(good) || path.endsWith("_" + good)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isLateResource(String path) {
        return path.equals("ender_pearl")
                || path.equals("ender_eye")
                || path.equals("end_stone")
                || path.equals("chorus_fruit")
                || path.equals("popped_chorus_fruit")
                || path.equals("shulker_shell")
                || path.equals("dragon_egg")
                || path.equals("dragon_breath")
                || path.equals("netherite_ingot")
                || path.equals("netherite_block")
                || path.equals("blaze_rod")
                || path.equals("blaze_powder")
                || path.equals("ghast_tear")
                || path.equals("magma_cream")
                || path.equals("nether_wart")
                || path.equals("quartz")
                || path.equals("glowstone_dust")
                || path.equals("ancient_debris")
                || path.equals("netherite_scrap");
    }

    private static boolean isFinishedDevice(String namespace, String path) {
        return containsAny(path, "terminal", "controller", "machine", "drive",
                "interface", "pattern", "crafting_cpu", "spatial", "quantum",
                "dimension_card", "infinity_card", "conduit", "beacon",
                "end_crystal", "spawner", "shulker_box", "backpack", "toolbox");
    }

    private static boolean isVanillaDisplayOrUtility(String path) {
        return path.equals("item_frame")
                || path.equals("glow_item_frame")
                || path.endsWith("_item_frame")
                || path.contains("display_case")
                || path.contains("display_stand")
                || path.contains("display_shelf")
                || path.contains("display_rack")
                || path.contains("showcase")
                || path.contains("display")
                || path.endsWith("_shelf")
                || path.equals("painting")
                || path.equals("armor_stand")
                || path.equals("flower_pot")
                || path.equals("decorated_pot")
                || path.equals("lectern")
                || path.equals("cartography_table")
                || path.equals("smithing_table")
                || path.equals("fletching_table")
                || path.equals("loom")
                || path.equals("stonecutter")
                || path.equals("grindstone")
                || path.equals("composter")
                || path.equals("cauldron")
                || path.equals("anvil")
                || path.equals("enchanting_table");
    }

    private static boolean isToolOrCombat(String namespace, String path) {
        if (namespace.startsWith("fantasy_weapons")
                || namespace.contains("magistuarmory")
                || namespace.contains("immersive_armors")
                || namespace.contains("ts_multitools")) {
            return true;
        }
        return containsAny(path, "sword", "pickaxe", "shovel", "helmet",
                "chestplate", "leggings", "boots", "crossbow", "trident",
                "shield", "multitool", "fishing_rod", "weapon_", "dagger",
                "katana", "halberd", "polearm", "claymore", "spear", "scythe",
                "battleaxe", "_on_a_stick", "name_tag", "saddle", "lead",
                "compass", "clock", "_map", "bucket")
                || path.endsWith("_axe")
                || path.startsWith("axe_");
    }

    private static boolean containsAny(String value, String... needles) {
        for (String needle : needles) {
            if (value.contains(needle)) {
                return true;
            }
        }
        return false;
    }
}
