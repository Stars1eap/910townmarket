package com.starsleap.townmarket;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class EconomyConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public int version = 2;
    public String packName = "910 Economy";
    public String description = "910 Townmarket 共享团队经济与价格趋势参数";
    public String windowTitle = "910菜市场";
    public boolean enabled = true;
    public boolean freeAePower = false;
    public double buyMultiplier = 1.58;
    public double sellMultiplier = 0.62;
    public double minItemMultiplier = 0.60;
    public double maxItemMultiplier = 1.80;
    public double minCategoryIndex = 0.70;
    public double maxCategoryIndex = 1.45;
    public double dailyCategoryChange = 0.05;
    public double categoryDemandImpact = 0.10;
    public double categoryMeanReversion = 0.04;
    public double categoryNoise = 0.012;
    public double itemFollowStrength = 0.30;
    public double itemDemandImpact = 0.018;
    public double itemNoise = 0.010;
    public int orderDeliveryDays = 0;
    public int maxDailySellPerItem = 0;
    public double preparedFoodCraftingMarkup = 1.20;
    public double preparedFoodProcessingBonus = 2.0;
    public double preparedFoodMaxBaseMultiplier = 4.0;
    public List<String> sellAllowedCategories = new java.util.ArrayList<>(
            List.of("fish", "crops", "products", "ores", "prepared_food")
    );
    public List<String> buyDeniedCategories = new java.util.ArrayList<>(
            List.of("prepared_food")
    );
    public List<String> sellDeniedPaths = new java.util.ArrayList<>(
            List.of("_nugget", "_block")
    );
    public List<String> sellDeniedItems = new java.util.ArrayList<>();
    public Map<String, Double> sellValueCaps = new LinkedHashMap<>();
    public Map<String, String> freeBuyItemsByChannel = new LinkedHashMap<>();
    public Map<String, Double> categoryBaseMultipliers = new LinkedHashMap<>();

    public static EconomyConfig load(Path file) {
        if (!Files.isRegularFile(file)) {
            try {
                BundledConfigs.copyResource("910-economy.json", file);
            } catch (Exception exception) {
                TownMarketMod.LOGGER.error(
                        "Failed to generate bundled economy config {}",
                        file,
                        exception
                );
            }
        }
        if (Files.isRegularFile(file)) {
            try {
                String content = Files.readString(file);
                EconomyConfig config = GSON.fromJson(
                        content,
                        EconomyConfig.class
                );
                if (config != null) {
                    config.ensureValid();
                    if (config.version < 2) {
                        // Version 2 removes delivery waits and hard daily sale quotas.
                        config.version = 2;
                        config.orderDeliveryDays = 0;
                        config.maxDailySellPerItem = 0;
                        config.save(file);
                    } else if (!content.contains("\"maxDailySellPerItem\"")
                            || !content.contains("\"preparedFoodCraftingMarkup\"")
                            || !content.contains("\"sellDeniedItems\"")
                            || !content.contains("\"sellValueCaps\"")
                            || !content.contains("\"freeBuyItemsByChannel\"")
                            || !content.contains("\"freeAePower\"")
                            || !content.contains("\"windowTitle\"")) {
                        config.save(file);
                    }
                    return config;
                }
            } catch (Exception exception) {
                TownMarketMod.LOGGER.error("Failed to load economy config from {}", file, exception);
            }
        }
        EconomyConfig fallback = new EconomyConfig();
        fallback.ensureValid();
        return fallback;
    }

    public void save(Path file) {
        try {
            AtomicFiles.writeString(file, GSON.toJson(this), true);
        } catch (Exception exception) {
            TownMarketMod.LOGGER.error("Failed to save economy config to {}", file, exception);
        }
    }

    public EconomyConfig effective() {
        return enabled ? this : new EconomyConfig().validated();
    }

    public double categoryBaseMultiplier(String category) {
        return categoryBaseMultipliers.getOrDefault(category, 1.0);
    }

    private EconomyConfig validated() {
        ensureValid();
        return this;
    }

    private void ensureValid() {
        buyMultiplier = clamp(buyMultiplier, 1.0, 4.0);
        sellMultiplier = clamp(sellMultiplier, 0.10, 1.0);
        minItemMultiplier = clamp(minItemMultiplier, 0.20, 1.0);
        maxItemMultiplier = clamp(maxItemMultiplier, 1.0, 4.0);
        minCategoryIndex = clamp(minCategoryIndex, 0.30, 1.0);
        maxCategoryIndex = clamp(maxCategoryIndex, 1.0, 3.0);
        dailyCategoryChange = clamp(dailyCategoryChange, 0.01, 0.20);
        categoryDemandImpact = clamp(categoryDemandImpact, 0.0, 0.50);
        categoryMeanReversion = clamp(categoryMeanReversion, 0.0, 0.50);
        categoryNoise = clamp(categoryNoise, 0.0, 0.10);
        itemFollowStrength = clamp(itemFollowStrength, 0.05, 1.0);
        itemDemandImpact = clamp(itemDemandImpact, 0.0, 0.20);
        itemNoise = clamp(itemNoise, 0.0, 0.10);
        // Kept as compatibility fields for older configs. Zero means no restriction.
        orderDeliveryDays = 0;
        maxDailySellPerItem = 0;
        preparedFoodCraftingMarkup = clamp(preparedFoodCraftingMarkup, 1.0, 3.0);
        preparedFoodProcessingBonus = clamp(preparedFoodProcessingBonus, 0.0, 50.0);
        preparedFoodMaxBaseMultiplier = clamp(preparedFoodMaxBaseMultiplier, 1.0, 10.0);
        if (sellAllowedCategories == null) {
            sellAllowedCategories = new java.util.ArrayList<>();
        } else {
            sellAllowedCategories.removeIf(value -> value == null || value.isBlank());
        }
        if (buyDeniedCategories == null) {
            buyDeniedCategories = new java.util.ArrayList<>();
        } else {
            buyDeniedCategories.removeIf(value -> value == null || value.isBlank());
        }
        if (sellDeniedPaths == null) {
            sellDeniedPaths = new java.util.ArrayList<>();
        } else {
            sellDeniedPaths.removeIf(value -> value == null || value.isBlank());
        }
        if (sellDeniedItems == null) {
            sellDeniedItems = new java.util.ArrayList<>();
        } else {
            sellDeniedItems.removeIf(value -> value == null || value.isBlank());
        }
        if (sellValueCaps == null) {
            sellValueCaps = new LinkedHashMap<>();
        } else {
            sellValueCaps.entrySet().removeIf(entry ->
                    entry.getKey() == null
                            || entry.getValue() == null
                            || !Double.isFinite(entry.getValue()));
        }
        if (freeBuyItemsByChannel == null) {
            freeBuyItemsByChannel = new LinkedHashMap<>();
        } else {
            freeBuyItemsByChannel.entrySet().removeIf(entry ->
                    entry.getKey() == null
                            || entry.getValue() == null
                            || entry.getValue().isBlank());
        }
        if (sellValueCaps.isEmpty()) {
            sellValueCaps.put("minecraft:bread", 2.0);
            sellValueCaps.put("minecraft:cookie", 1.0);
            sellValueCaps.put("minecraft:cake", 3.0);
            sellValueCaps.put("minecraft:pumpkin_pie", 2.5);
            sellValueCaps.put("minecraft:apple", 2.0);
            sellValueCaps.put("minecraft:golden_carrot", 2.5);
            sellValueCaps.put("minecraft:golden_apple", 4.0);
            sellValueCaps.put("minecraft:cooked_cod", 2.5);
            sellValueCaps.put("minecraft:cooked_salmon", 3.0);
        }
        if (categoryBaseMultipliers == null) {
            categoryBaseMultipliers = new LinkedHashMap<>();
        } else {
            categoryBaseMultipliers.entrySet().removeIf(entry ->
                    entry.getKey() == null
                            || entry.getValue() == null
                            || !Double.isFinite(entry.getValue()));
        }
        if (categoryBaseMultipliers.isEmpty()) {
            categoryBaseMultipliers.put("fish", 1.0);
            categoryBaseMultipliers.put("farm", 1.0);
            categoryBaseMultipliers.put("ranch", 1.0);
            categoryBaseMultipliers.put("mineral", 1.0);
            categoryBaseMultipliers.put("building", 1.0);
            categoryBaseMultipliers.put("furnishing", 1.0);
            categoryBaseMultipliers.put("exploration", 1.0);
            categoryBaseMultipliers.put("technology", 1.0);
        }
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    public boolean sellCategoryAllowed(String category) {
        return sellAllowedCategories.stream().anyMatch(
                value -> value.equalsIgnoreCase(category)
        );
    }

    public boolean buyCategoryDenied(String category) {
        return buyDeniedCategories.stream().anyMatch(
                value -> value.equalsIgnoreCase(category)
        );
    }

    public boolean sellPathDenied(String itemId) {
        String path = itemId.toLowerCase(Locale.ROOT);
        path = path.contains(":") ? path.substring(path.indexOf(':') + 1) : path;
        String finalPath = path;
        return sellDeniedPaths.stream().anyMatch(
                suffix -> finalPath.endsWith(suffix.toLowerCase(Locale.ROOT))
        );
    }

    public boolean sellItemDenied(String itemId) {
        return sellDeniedItems.stream().anyMatch(value -> value.equalsIgnoreCase(itemId));
    }

    public boolean hasSellValueCap(String itemId) {
        return sellValueCaps.containsKey(itemId);
    }

    public double sellValueCap(String itemId) {
        return sellValueCaps.getOrDefault(itemId, Double.MAX_VALUE);
    }

    public String freeBuyChannel(String itemId) {
        return freeBuyItemsByChannel.getOrDefault(itemId, "");
    }

    public boolean compressedResourceBlock(String category, String itemId) {
        if (!"ores".equalsIgnoreCase(category)) {
            return false;
        }
        String path = itemId.toLowerCase(Locale.ROOT);
        path = path.contains(":") ? path.substring(path.indexOf(':') + 1) : path;
        return path.endsWith("_block");
    }
}

