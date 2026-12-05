package com.starsleap.townmarket;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Estimates stable base prices without relying on an item's display name.
 *
 * <p>Explicit values win first, then recipe cost is evaluated recursively, and finally a
 * conservative material/stack fallback is used. The result is a base price before the
 * category index, supply/demand multiplier and buy/sell spreads are applied.</p>
 */
final class MarketValuation {
    private static final Map<String, Double> EXPLICIT_PRICES = Map.ofEntries(
            Map.entry("minecraft:barrier", 0.0),
            Map.entry("minecraft:command_block", 0.0),
            Map.entry("minecraft:structure_block", 0.0),
            Map.entry("minecraft:debug_stick", 0.0),
            Map.entry("minecraft:beacon", 6800.0),
            Map.entry("minecraft:nether_star", 4200.0),
            Map.entry("minecraft:dragon_egg", 18000.0),
            Map.entry("minecraft:elytra", 6000.0),
            Map.entry("minecraft:enchanted_golden_apple", 3600.0),
            Map.entry("minecraft:golden_apple", 420.0),
            Map.entry("minecraft:totem_of_undying", 3600.0),
            Map.entry("minecraft:trident", 2400.0),
            Map.entry("minecraft:heart_of_the_sea", 1800.0),
            Map.entry("minecraft:conduit", 2600.0),
            Map.entry("minecraft:nautilus_shell", 260.0),
            Map.entry("minecraft:end_crystal", 2400.0),
            Map.entry("minecraft:ender_pearl", 90.0),
            Map.entry("minecraft:ender_eye", 160.0),
            Map.entry("minecraft:shulker_shell", 700.0),
            Map.entry("minecraft:echo_shard", 520.0),
            Map.entry("minecraft:recovery_compass", 1400.0),
            Map.entry("minecraft:heavy_core", 4200.0),
            Map.entry("minecraft:netherite_ingot", 320.0),
            Map.entry("aeinfinitybooster:infinity_card", 4800.0),
            Map.entry("aeinfinitybooster:dimension_card", 16000.0),
            Map.entry("ae2:creative_energy_cell", 0.0),
            Map.entry("ae2:creative_storage_cell", 200000.0),
            Map.entry("ae2:controller", 3200.0),
            Map.entry("ae2:drive", 1800.0),
            Map.entry("ae2:wireless_access_point", 1200.0),
            Map.entry("ae2:wireless_terminal", 1800.0),
            Map.entry("ae2:wireless_crafting_terminal", 2800.0),
            Map.entry("ae2:quantum_ring", 12000.0),
            Map.entry("ae2:quantum_link", 18000.0),
            Map.entry("ae2:spatial_anchor", 14000.0),
            Map.entry("ae2:spatial_pylon", 4200.0),
            Map.entry("ae2:spatial_io_port", 7200.0),
            Map.entry("ae2:item_storage_cell_1k", 180.0),
            Map.entry("ae2:item_storage_cell_4k", 420.0),
            Map.entry("ae2:item_storage_cell_16k", 900.0),
            Map.entry("ae2:item_storage_cell_64k", 2200.0),
            Map.entry("ae2:item_storage_cell_256k", 7600.0),
            Map.entry("ae2:fluid_storage_cell_1k", 220.0),
            Map.entry("ae2:fluid_storage_cell_4k", 520.0),
            Map.entry("ae2:fluid_storage_cell_16k", 1200.0),
            Map.entry("ae2:fluid_storage_cell_64k", 3200.0),
            Map.entry("ae2:fluid_storage_cell_256k", 9600.0),
            Map.entry("ts_multitools:netherite_multitool", 6000.0),
            Map.entry("ts_multitools:diamond_multitool", 2600.0),
            Map.entry("ts_multitools:golden_multitool", 1000.0),
            Map.entry("ts_multitools:iron_multitool", 700.0),
            Map.entry("ts_multitools:copper_multitool", 420.0)
    );

    private static Map<Item, List<RecipeValue>> recipeCache;
    private static final Map<String, Double> priceCache = new HashMap<>();

    private MarketValuation() {
    }

    static double estimate(String itemId, int maxStackSize) {
        String id = itemId.toLowerCase(Locale.ROOT);
        Double explicit = EXPLICIT_PRICES.get(id);
        if (explicit != null) {
            return normalizePrice(id, maxStackSize, Math.max(0.0, explicit));
        }

        Double cached = priceCache.get(id);
        if (cached != null) {
            return cached;
        }

        double result = estimateRecursive(id, maxStackSize, new HashSet<>());
        priceCache.put(id, result);
        return result;
    }

    static void clearCache() {
        recipeCache = null;
        priceCache.clear();
    }

    static int updateRecipeValues(MarketCatalog catalog, MinecraftServer server) {
        if (catalog == null || server == null) {
            return 0;
        }
        clearCache();
        int updates = 0;
        for (Map.Entry<String, MarketCatalog.Entry> mapEntry : catalog.items.entrySet()) {
            MarketCatalog.Entry entry = mapEntry.getValue();
            if (entry == null) {
                continue;
            }
            Item item = item(mapEntry.getKey());
            if (item == null) {
                continue;
            }
            double estimated = estimate(
                    mapEntry.getKey(),
                    item.getDefaultInstance().getMaxStackSize()
            );
            if (Math.abs(entry.basePrice - estimated) >= 0.01) {
                entry.basePrice = estimated;
                updates++;
            }
        }
        return updates;
    }

    private static double recipeEstimate(String itemId, int maxStackSize, Set<String> visiting) {
        if (!visiting.add(itemId)) {
            return Double.NaN;
        }
        try {
            Item item = item(itemId);
            if (item == null) {
                return Double.NaN;
            }
            List<RecipeValue> variants = recipes().get(item);
            if (variants == null || variants.isEmpty()) {
                return Double.NaN;
            }

            double best = Double.POSITIVE_INFINITY;
            for (RecipeValue variant : variants) {
                double total = 0.0;
                boolean complete = true;
                for (IngredientValue ingredient : variant.ingredients) {
                    double unit = estimateRecursive(
                            ingredient.itemId,
                            ingredient.maxStackSize,
                            visiting
                    );
                    if (!Double.isFinite(unit)) {
                        complete = false;
                        break;
                    }
                    total += unit * ingredient.count;
                }
                if (!complete || total <= 0.0) {
                    continue;
                }
                double output = Math.max(1, variant.outputCount);
                double premium = variant.furnace ? 0.20 : 0.06;
                best = Math.min(best, total / output * (1.0 + premium));
            }
            return Double.isFinite(best) ? best : Double.NaN;
        } finally {
            visiting.remove(itemId);
        }
    }

    private static double estimateRecursive(
            String itemId,
            int maxStackSize,
            Set<String> visiting
    ) {
        Double explicit = EXPLICIT_PRICES.get(itemId);
        if (explicit != null) {
            return Math.max(0.0, explicit);
        }
        Double cached = priceCache.get(itemId);
        if (cached != null) {
            return cached;
        }
        double fallback = fallback(itemId, maxStackSize);
        double recipe = recipeEstimate(itemId, maxStackSize, visiting);
        double result = Double.isFinite(recipe) && recipe > 0.0
                ? Math.max(fallback, recipe)
                : fallback;
        result = normalizePrice(itemId, maxStackSize, result);
        priceCache.put(itemId, result);
        return result;
    }

    static double clampToTier(double base, double value) {
        if (base <= 0.0 || value <= 0.0) {
            return Math.max(0.0, value);
        }
        PriceTier tier = PriceTier.forBase(base);
        return roundTwo(clamp(value, tier.min, tier.max));
    }

    private static double normalizePrice(String itemId, int maxStackSize, double raw) {
        if (raw <= 0.0) {
            return 0.0;
        }
        PriceTier tier = PriceTier.forRaw(raw);
        PriceTier rarityTier = rarityTier(itemId);
        if (rarityTier != null && rarityTier.ordinal() > tier.ordinal()) {
            tier = rarityTier;
        }
        return roundTwo(clamp(raw, tier.min, tier.max));
    }

    private static PriceTier rarityTier(String itemId) {
        Item item = item(itemId);
        if (item == null) {
            return null;
        }
        Rarity rarity = item.getDefaultInstance().getRarity();
        return switch (rarity) {
            case UNCOMMON -> PriceTier.UNCOMMON;
            case RARE -> PriceTier.RARE;
            case EPIC -> PriceTier.EPIC;
            default -> null;
        };
    }

    private static double roundTwo(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static double fallback(String itemId, int maxStackSize) {
        String namespace = itemId.contains(":") ? itemId.substring(0, itemId.indexOf(':')) : "minecraft";
        String path = itemId.contains(":") ? itemId.substring(itemId.indexOf(':') + 1) : itemId;

        if (path.contains("creative_energy")) {
            return 0.0;
        }
        if (path.contains("creative_storage")) {
            return 200000.0;
        }
        if (isTechnologyNamespace(namespace)) {
            if (path.contains("dimension_card")) {
                return 16000.0;
            }
            if (path.contains("infinity_card")) {
                return 4800.0;
            }
            if (path.contains("quantum") || path.contains("spatial_anchor")) {
                return 12000.0;
            }
            if (path.contains("controller")) {
                return 3200.0;
            }
            if (path.contains("wireless_crafting")) {
                return 2800.0;
            }
            if (path.contains("wireless_terminal") || path.contains("crafting_terminal")) {
                return 1800.0;
            }
            if (path.contains("drive")) {
                return 1800.0;
            }
            if (path.contains("256k")) {
                return path.contains("fluid") ? 9600.0 : 7600.0;
            }
            if (path.contains("64k")) {
                return path.contains("fluid") ? 3200.0 : 2200.0;
            }
            if (path.contains("16k")) {
                return path.contains("fluid") ? 1200.0 : 900.0;
            }
            if (path.contains("4k")) {
                return path.contains("fluid") ? 520.0 : 420.0;
            }
            if (path.contains("cell")) {
                return 240.0;
            }
            if (path.contains("pattern") || path.contains("interface")
                    || path.contains("bus") || path.contains("emitter")) {
                return 180.0;
            }
            return maxStackSize >= 64 ? 80.0 : 160.0;
        }

        if (path.endsWith("_spawn_egg")) {
            return 110.0;
        }
        if (path.contains("netherite")) {
            return 320.0;
        }
        if (path.equals("diamond") || path.equals("diamond_block")) {
            return 46.0;
        }
        if (path.contains("diamond") && !path.contains("ore")) {
            return 42.0;
        }
        if (path.contains("emerald") && !path.contains("block")) {
            return 12.0;
        }
        if (path.contains("gold_ingot") || path.contains("raw_gold")) {
            return 16.0;
        }
        if (path.contains("iron_ingot") || path.contains("raw_iron")) {
            return 11.0;
        }
        if (path.contains("copper_ingot") || path.contains("raw_copper")) {
            return 5.0;
        }
        if (path.contains("lapis") || path.contains("redstone") || path.contains("amethyst")) {
            return 6.0;
        }
        if (path.contains("coal") || path.contains("charcoal")) {
            return 3.0;
        }
        if (path.endsWith("_nugget")) {
            return 1.0;
        }
        if (path.endsWith("_ingot")) {
            return 9.0;
        }
        if (path.startsWith("raw_") || path.endsWith("_raw")) {
            return 6.0;
        }
        if (path.contains("cooked_") || path.startsWith("fried_")
                || path.contains("fish_and_chips")) {
            return 8.5;
        }
        if (path.contains("fish")
                || path.contains("cod")
                || path.contains("salmon")
                || path.contains("tuna")
                || path.contains("trout")
                || path.contains("bass")
                || path.contains("carp")
                || path.contains("eel")
                || path.contains("shark")) {
            return 4.5;
        }
        if (path.endsWith("_seeds") || path.equals("seeds")) {
            return 2.0;
        }
        if (path.equals("wheat")
                || path.equals("carrot")
                || path.equals("potato")
                || path.equals("beetroot")) {
            return 3.0;
        }
        if (path.equals("egg")
                || path.equals("feather")
                || path.equals("leather")
                || path.equals("rabbit_hide")
                || path.equals("honeycomb")) {
            return 4.0;
        }
        if (path.equals("milk_bucket")
                || path.equals("honey_bottle")
                || path.contains("wool")) {
            return 6.0;
        }
        if (path.contains("sword")
                || path.contains("pickaxe")
                || path.contains("axe")
                || path.contains("shovel")
                || path.contains("hoe")
                || path.contains("helmet")
                || path.contains("chestplate")
                || path.contains("leggings")
                || path.contains("boots")) {
            return 24.0;
        }
        if (path.contains("log")
                || path.contains("planks")
                || path.contains("cobblestone")
                || path.equals("stone")
                || path.equals("dirt")
                || path.equals("sand")
                || path.equals("gravel")) {
            return 1.0;
        }
        if (path.contains("bread")
                || path.contains("stew")
                || path.contains("soup")
                || path.contains("pie")
                || path.contains("meal")) {
            return 8.0;
        }
        return maxStackSize >= 64 ? 1.5 : 5.0;
    }

    private static Map<Item, List<RecipeValue>> recipes() {
        if (recipeCache != null) {
            return recipeCache;
        }
        Map<Item, List<RecipeValue>> built = new HashMap<>();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.overworld() == null) {
            recipeCache = Map.of();
            return recipeCache;
        }

        var context = SlotDisplayContext.fromLevel(server.overworld());
        for (var holder : server.getRecipeManager().getRecipes()) {
            var recipe = holder.value();
            for (var display : recipe.display()) {
                ItemStack result;
                List<SlotDisplay> ingredientDisplays;
                boolean furnace = false;
                if (display instanceof ShapedCraftingRecipeDisplay shaped) {
                    result = shaped.result().resolveForFirstStack(context);
                    ingredientDisplays = shaped.ingredients();
                } else if (display instanceof ShapelessCraftingRecipeDisplay shapeless) {
                    result = shapeless.result().resolveForFirstStack(context);
                    ingredientDisplays = shapeless.ingredients();
                } else if (display instanceof FurnaceRecipeDisplay furnaceDisplay) {
                    result = furnaceDisplay.result().resolveForFirstStack(context);
                    ingredientDisplays = List.of(furnaceDisplay.ingredient());
                    furnace = true;
                } else {
                    continue;
                }
                if (result.isEmpty()) {
                    continue;
                }

                List<IngredientValue> ingredients = new ArrayList<>();
                for (SlotDisplay ingredientDisplay : ingredientDisplays) {
                    ItemStack stack = ingredientDisplay.resolveForFirstStack(context);
                    if (stack.isEmpty()) {
                        continue;
                    }
                    Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                    if (id == null) {
                        continue;
                    }
                    ingredients.add(new IngredientValue(
                            id.toString(),
                            Math.max(1, stack.getMaxStackSize()),
                            Math.max(1, stack.getCount())
                    ));
                }
                if (ingredients.isEmpty()) {
                    continue;
                }
                built.computeIfAbsent(result.getItem(), ignored -> new ArrayList<>())
                        .add(new RecipeValue(
                                List.copyOf(ingredients),
                                Math.max(1, result.getCount()),
                                furnace
                        ));
            }
        }
        recipeCache = Map.copyOf(built);
        return recipeCache;
    }

    private static Item item(String itemId) {
        Identifier id = Identifier.tryParse(itemId);
        if (id == null) {
            return null;
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        return item == null || item == net.minecraft.world.item.Items.AIR ? null : item;
    }

    private static boolean isTechnologyNamespace(String namespace) {
        return namespace.equals("ae2")
                || namespace.startsWith("ae2")
                || namespace.equals("appliedenergistics2")
                || namespace.startsWith("aeinfinity")
                || namespace.startsWith("sophisticated")
                || namespace.startsWith("megacells")
                || namespace.startsWith("applied");
    }

    private record IngredientValue(String itemId, int maxStackSize, int count) {
    }

    private record RecipeValue(
            List<IngredientValue> ingredients,
            int outputCount,
            boolean furnace
    ) {
    }

    private enum PriceTier {
        COMMON(0.50, 4.99),
        UNCOMMON(5.00, 19.99),
        RARE(20.00, 79.99),
        EPIC(80.00, 349.99),
        LEGENDARY(350.00, 1_999.99),
        MYTHIC(2_000.00, 500_000.00);

        private final double min;
        private final double max;

        PriceTier(double min, double max) {
            this.min = min;
            this.max = max;
        }

        private static PriceTier forRaw(double value) {
            if (value < 5.0) {
                return COMMON;
            }
            if (value < 20.0) {
                return UNCOMMON;
            }
            if (value < 80.0) {
                return RARE;
            }
            if (value < 350.0) {
                return EPIC;
            }
            if (value < 2_000.0) {
                return LEGENDARY;
            }
            return MYTHIC;
        }

        private static PriceTier forBase(double value) {
            return forRaw(value);
        }
    }
}
