package com.starsleap.townmarket;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class PreparedFoodRecipes {
    private static Map<net.minecraft.world.item.Item, List<RecipeValue>> cache;

    private PreparedFoodRecipes() {
    }

    public static double sellValue(
            ServerPlayer player,
            MarketState market,
            String itemId,
            int maxStackSize,
            int count
    ) {
        double base = market.sellValue(itemId, maxStackSize, count);
        EconomyConfig config = TownMarketMod.economyConfig();
        double cap = config.sellValueCap(itemId);
        if (!"prepared_food".equals(TownMarketMod.categoryOf(itemId))) {
            return Math.min(base, cap * count);
        }
        Identifier id = Identifier.tryParse(itemId);
        if (id == null) {
            return base;
        }
        var item = BuiltInRegistries.ITEM.getValue(id);
        Map<net.minecraft.world.item.Item, List<RecipeValue>> recipes = recipes(player.level());
        List<RecipeValue> variants = recipes.get(item);
        if (variants == null || variants.isEmpty()) {
            return base;
        }

        double unitBase = base / Math.max(1, count);
        double bestUnit = Double.MAX_VALUE;
        double bestMarketBuyUnit = Double.MAX_VALUE;
        for (RecipeValue variant : variants) {
            double ingredients = 0.0;
            double marketBuy = 0.0;
            for (IngredientValue ingredient : variant.ingredients) {
                ingredients += market.sellValue(
                        ingredient.itemId,
                        ingredient.stack.getMaxStackSize(),
                        ingredient.count
                );
                marketBuy += market.buyCost(
                        ingredient.itemId,
                        ingredient.stack.getMaxStackSize(),
                        ingredient.count
                );
            }
            double unit = ingredients / Math.max(1, variant.outputCount);
            if (unit < bestUnit) {
                bestUnit = unit;
                bestMarketBuyUnit = marketBuy / Math.max(1, variant.outputCount);
            }
        }
        if (!Double.isFinite(bestUnit) || bestUnit <= 0.0) {
            return base;
        }

        double crafted = bestUnit * config.preparedFoodCraftingMarkup
                + config.preparedFoodProcessingBonus;
        double maximum = unitBase * config.preparedFoodMaxBaseMultiplier;
        double antiArbitrageCap = bestMarketBuyUnit * 0.90;
        double unitValue = Math.min(
                Math.max(unitBase, Math.min(crafted, maximum)),
                Math.min(cap, antiArbitrageCap)
        );
        return Math.round(unitValue * count * 100.0) / 100.0;
    }

    public static void clearCache() {
        cache = null;
    }

    private static Map<net.minecraft.world.item.Item, List<RecipeValue>> recipes(
            ServerLevel level
    ) {
        if (cache != null) {
            return cache;
        }
        Map<net.minecraft.world.item.Item, List<RecipeValue>> built = new HashMap<>();
        var context = SlotDisplayContext.fromLevel(level);
        for (var holder : level.getServer().getRecipeManager().getRecipes()) {
            var recipe = holder.value();
            for (var display : recipe.display()) {
                ItemStack result;
                List<SlotDisplay> ingredientDisplays;
                if (display instanceof ShapedCraftingRecipeDisplay shaped) {
                    result = shaped.result().resolveForFirstStack(context);
                    ingredientDisplays = shaped.ingredients();
                } else if (display instanceof ShapelessCraftingRecipeDisplay shapeless) {
                    result = shapeless.result().resolveForFirstStack(context);
                    ingredientDisplays = shapeless.ingredients();
                } else if (display instanceof FurnaceRecipeDisplay furnace) {
                    result = furnace.result().resolveForFirstStack(context);
                    ingredientDisplays = List.of(furnace.ingredient());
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
                    Identifier ingredientId = BuiltInRegistries.ITEM.getKey(stack.getItem());
                    if (ingredientId == null) {
                        continue;
                    }
                    ingredients.add(new IngredientValue(
                            ingredientId.toString(),
                            stack.copyWithCount(1),
                            Math.max(1, stack.getCount())
                    ));
                }
                if (ingredients.isEmpty()) {
                    continue;
                }
                built.computeIfAbsent(result.getItem(), ignored -> new ArrayList<>())
                        .add(new RecipeValue(ingredients, Math.max(1, result.getCount())));
            }
        }
        cache = built;
        return cache;
    }

    private record RecipeValue(List<IngredientValue> ingredients, int outputCount) {
    }

    private record IngredientValue(String itemId, ItemStack stack, int count) {
    }
}
