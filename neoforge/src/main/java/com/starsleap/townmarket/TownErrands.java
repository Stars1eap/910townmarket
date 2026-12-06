package com.starsleap.townmarket;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Map;

final class TownErrands {
    private static final Map<String, Errand> ERRANDS = Map.of(
            "blacksmith", new Errand("给炉火添炭", "雨水打湿了木炭。先拿些干煤来，我得把炉火维持到傍晚。",
                    Items.COAL, 4, "煤炭", Items.TORCH, 12, "火把"),
            "innkeeper", new Errand("给旅店备些小麦", "北门的赶车人留宿，明早又得多烤几张饼。能分我一点小麦吗？",
                    Items.WHEAT, 6, "小麦", Items.BREAD, 4, "面包"),
            "quartermaster", new Errand("补齐仓库包装", "一批木箱淋了雨。拿些木板来，明早之前还赶得及重新封箱。",
                    Items.SPRUCE_PLANKS, 8, "云杉木板", Items.BARREL, 1, "木桶"),
            "baker", new Errand("给面包房取水", "炉子预热好了，水桶却空了。替我打桶水，我给你留份刚出炉的。",
                    Items.WATER_BUCKET, 1, "水桶", Items.BREAD, 4, "面包"),
            "gardener", new Errand("给街角补种", "货车碾坏了街角的花。带几朵蒲公英来，我会把它们挪到石栏里面。",
                    Items.DANDELION, 3, "蒲公英", Items.FLOWER_POT, 3, "花盆"),
            "gatekeeper", new Errand("给北门的灯留备件", "夜里换班时很难找东西。帮我捎几把火把，我在门洞里放一份备用。",
                    Items.TORCH, 6, "火把", Items.LANTERN, 1, "提灯"));

    private TownErrands() {
    }

    static String option(ServerPlayer player, String role) {
        Errand errand = ERRANDS.get(role);
        if (errand == null || "done".equals(progress(player, role))) {
            return null;
        }
        return ("accepted".equals(progress(player, role)) ? "交付 · " : "委托 · ") + errand.title();
    }

    static String title(String role) {
        return ERRANDS.get(role).title();
    }

    static String journalLine(ServerPlayer player, String role) {
        Errand errand = ERRANDS.get(role);
        String status = switch (progress(player, role)) {
            case "done" -> "已完成";
            case "accepted" -> "待交付 " + errand.count() + " " + errand.materialName();
            default -> "待接取";
        };
        return TownNpcServices.title(role) + " · " + errand.title() + " · " + status;
    }

    static List<String> act(ServerPlayer player, String role) {
        Errand errand = ERRANDS.get(role);
        if (errand == null || "done".equals(progress(player, role))) {
            return List.of();
        }
        String objective = "交付 " + errand.count() + " × " + errand.materialName()
                + "，报酬 " + errand.rewardCount() + " × " + errand.rewardName() + "。";
        if (!"accepted".equals(progress(player, role))) {
            setProgress(player, role, "accepted");
            return List.of("“" + errand.request() + "”", objective);
        }
        var inventory = player.getInventory();
        int available = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(errand.material()) && !stack.has(DataComponents.CUSTOM_NAME)) {
                available += stack.getCount();
            }
        }
        if (available < errand.count()) {
            return List.of("还需要 " + (errand.count() - available) + " × " + errand.materialName() + "。", objective);
        }
        int remaining = errand.count();
        for (int slot = 0; slot < 36 && remaining > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(errand.material()) && !stack.has(DataComponents.CUSTOM_NAME)) {
                int count = Math.min(remaining, stack.getCount());
                inventory.removeItem(slot, count);
                remaining -= count;
            }
        }
        setProgress(player, role, "done");
        if (errand.material() == Items.WATER_BUCKET) {
            give(player, new ItemStack(Items.BUCKET));
        }
        give(player, new ItemStack(errand.reward(), errand.rewardCount()));
        return List.of("“齐了，谢谢你跑这一趟。收下这点报酬吧。”",
                "已获得 " + errand.rewardCount() + " × " + errand.rewardName() + "。");
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        player.getInventory().add(stack);
        if (!stack.isEmpty()) {
            player.drop(stack, false, Prediction.SERVER_ONLY);
        }
    }

    private static String progress(ServerPlayer player, String role) {
        return TownMarketMod.teamStore().dialogueNodes.getOrDefault(key(player, role), "");
    }

    private static void setProgress(ServerPlayer player, String role, String stage) {
        TownMarketMod.teamStore().dialogueNodes.put(key(player, role), stage);
        TownMarketMod.saveTeamData();
    }

    private static String key(ServerPlayer player, String role) {
        return player.getUUID() + "|errand:" + role;
    }

    private record Errand(String title, String request, Item material, int count, String materialName,
                          Item reward, int rewardCount, String rewardName) {
    }
}
