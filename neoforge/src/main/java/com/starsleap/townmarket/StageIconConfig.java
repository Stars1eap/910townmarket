package com.starsleap.townmarket;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class StageIconConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "910-stage-icons.json";

    public int version = 1;
    public String description = "阶段图标与说明。icon 使用物品 ID；无法解析时自动回退。";
    public Map<String, Entry> channels = defaults();

    public static StageIconConfig load(Path directory) {
        Path file = directory.resolve(FILE_NAME);
        StageIconConfig config = null;
        if (Files.isRegularFile(file)) {
            try {
                config = GSON.fromJson(
                        Files.readString(file, StandardCharsets.UTF_8),
                        StageIconConfig.class
                );
            } catch (Exception exception) {
                TownMarketMod.LOGGER.error("Failed to read 910 stage icons {}", file, exception);
            }
        }
        if (config == null) {
            config = new StageIconConfig();
        }
        if (config.channels == null) {
            config.channels = defaults();
        }
        for (Map.Entry<String, Entry> entry : defaults().entrySet()) {
            config.channels.putIfAbsent(entry.getKey(), entry.getValue());
        }
        if (!Files.isRegularFile(file)) {
            try {
                Files.createDirectories(directory);
                Files.writeString(file, GSON.toJson(config), StandardCharsets.UTF_8);
            } catch (Exception exception) {
                TownMarketMod.LOGGER.error("Failed to create 910 stage icons {}", file, exception);
            }
        }
        return config;
    }

    public Item icon(String channel) {
        Entry entry = channels.get(channel);
        if (entry == null || entry.icon == null || entry.icon.isBlank()) {
            return Items.CLOCK;
        }
        Identifier id = Identifier.tryParse(entry.icon);
        if (id == null) {
            return Items.CLOCK;
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        return item == null || item == Items.AIR ? Items.CLOCK : item;
    }

    public String description(String channel) {
        Entry entry = channels.get(channel);
        return entry == null || entry.description == null ? "" : entry.description;
    }

    private static Map<String, Entry> defaults() {
        Map<String, Entry> values = new LinkedHashMap<>();
        values.put("fishing", entry("minecraft:fishing_rod", "解锁鱼类、水产和钓鱼用品。"));
        values.put("ranch", entry("minecraft:wheat", "解锁牧场饲料、养殖产物和动物用品。"));
        values.put("mining", entry("minecraft:iron_pickaxe", "解锁常用矿物、锭材和下一阶段材料。"));
        values.put("farming", entry("minecraft:wheat_seeds", "解锁种子、作物和厨房基础原料。"));
        values.put("architecture", entry("minecraft:bricks", "解锁城镇建筑与装饰材料。"));
        values.put("furnishing", entry("minecraft:oak_stairs", "解锁家具、收纳与陈设用品。"));
        values.put("exploration", entry("minecraft:spyglass", "解锁探索途中常见的交易物资。"));
        values.put("wardrobe", entry("minecraft:iron_chestplate", "解锁服饰、护甲和装扮用品。"));
        values.put("nether", entry("minecraft:wither_skeleton_skull", "进入下界后开放下界基础材料。"));
        values.put("end", entry("minecraft:end_crystal", "进入末地后开放末地基础材料。"));
        values.put("legend", entry("minecraft:elytra", "击败末影龙并完成终局条件后开放。"));
        values.put("module_ae_processing", entry("ae2:certus_quartz_crystal", "解锁 AE 压印与基础材料的购买。"));
        values.put("module_ae_network", entry("ae2:controller", "解锁 AE 网络常用材料。"));
        values.put("module_ae_automation", entry("ae2:pattern_provider", "解锁 AE 自动化常用材料。"));
        values.put("module_storage", entry("minecraft:chest", "解锁精妙存储相关基础材料。"));
        values.put("module_tools", entry("minecraft:iron_axe", "解锁多功能工具相关材料。"));
        values.put("module_weapons", entry("minecraft:iron_sword", "解锁武器相关材料。"));
        values.put("basic", entry("minecraft:grass_block", "基础市场，始终开放。"));
        return values;
    }

    private static Entry entry(String icon, String description) {
        Entry entry = new Entry();
        entry.icon = icon;
        entry.description = description;
        return entry;
    }

    public static final class Entry {
        public String icon = "";
        public String description = "";
    }
}
