package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

import java.util.ArrayList;
import java.util.List;

final class ProcurementService {
    private static final String TEAM_TAG = "townmarket910_procurement_team";

    private ProcurementService() {}

    static MarketState team(ServerPlayer player) {
        return TownMarketMod.teamStore().hasTeam(player.getUUID()) ? TownMarketMod.marketFor(player) : null;
    }

    static boolean suspended(ServerPlayer player) {
        return TownMarketMod.teamStore().procurementSuspensions.contains(player.getUUID().toString());
    }

    static boolean canAssemble(ServerPlayer player) {
        MarketState team = team(player);
        return team != null && TownMarketMod.procurementRules().qualified(team.procurement) && !suspended(player);
    }

    static boolean hasTerminal(ServerPlayer player) {
        MarketState team = team(player);
        if (team == null) {
            return false;
        }
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(ModItems.MARKET_TERMINAL.get())) {
                CustomData custom = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
                if (team.id.equals(custom.copyTag().getStringOr(TEAM_TAG, ""))) {
                    return true;
                }
            }
        }
        return false;
    }

    static void observeMilestones(ServerPlayer player) {
        MarketState team = team(player);
        if (team == null) {
            return;
        }
        var progress = team.procurement;
        boolean fortress = progress.fortress || achieved(player, team, ProcurementRules.FORTRESS);
        boolean endCity = progress.endCity || achieved(player, team, ProcurementRules.END_CITY);
        if (fortress != progress.fortress || endCity != progress.endCity) {
            progress.fortress = fortress;
            progress.endCity = endCity;
            TownMarketMod.saveTeamData();
        }
    }

    private static boolean achieved(ServerPlayer player, MarketState team, String id) {
        if (team.advancements.contains(id)) {
            return true;
        }
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(Identifier.parse(id));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    static boolean unlocked(ServerPlayer player, String stage) {
        MarketState team = team(player);
        return team != null && !suspended(player) && TownMarketMod.procurementRules().allows(
                team.procurement, stage
        );
    }

    static List<String> status(ServerPlayer player) {
        MarketState team = team(player);
        if (team == null) {
            return List.of("创建或加入团队后，全队共享委托、贡献和货款。");
        }
        var progress = team.procurement;
        var rules = TownMarketMod.procurementRules();
        var thresholds = rules.qualifications();
        List<String> lines = new ArrayList<>();
        lines.add("团队「" + team.name + "」 · " + progress.total() + " 单 · 贡献 "
                + progress.contribution() + " / " + thresholds.terminalContribution());
        lines.add("下界要塞里程碑 · " + mark(progress.fortress));
        lines.add("基础采购与终端组装 · " + mark(rules.qualified(progress)));
        lines.add("工坊采购 · " + mark(rules.workshop(progress)) + " · 累计 " + thresholds.workshopDeliveries()
                + " 单，或累计 " + thresholds.workshopAlternateDeliveries() + " 单且其中至少 "
                + thresholds.workshopContractDeliveries() + " 单为工坊补给");
        lines.add("稀有采购 · " + mark(rules.rare(progress)) + " · 开放工坊后累计 "
                + thresholds.rareDeliveries() + " 单，或探索末地城");
        for (var entry : rules.branches().entrySet()) {
            var branch = entry.getValue();
            if (branch != null && TownMarketMod.procurementStageHasGoods(entry.getKey())) {
                lines.add(rules.stageLabel(entry.getKey()) + " · " + mark(unlocked(player, entry.getKey()))
                        + " · 开放稀有采购并累计 " + Math.max(1, branch.deliveries()) + " 单");
            }
        }
        if (suspended(player)) {
            lines.add("管理员已暂停你的采购访问和终端组装。");
        }
        return lines;
    }

    private static String mark(boolean unlocked) {
        return unlocked ? "已开放" : "待达成";
    }

    static long day(ServerPlayer player) {
        return runtime(player) / 24_000L;
    }

    private static long runtime(ServerPlayer player) {
        return player.level().getServer().overworld().getGameTime();
    }

    static String untilNextDay(ServerPlayer player) {
        long seconds = (24_000L - Math.floorMod(runtime(player), 24_000L) + 19) / 20;
        return "距下一采购日约 " + (seconds / 60) + " 分 " + (seconds % 60) + " 秒（20 TPS，睡觉不加速）";
    }

    static Item contractItem(ProcurementRules.Contract contract) {
        return BuiltInRegistries.ITEM.getValue(Identifier.parse(contract.itemId()));
    }

    static void deliver(ServerPlayer player, ProcurementRules.Contract contract) {
        MarketState team = team(player);
        if (!TownVisits.requireRegistration(player)) return;
        if (!atCounter(player) || team == null || suspended(player)) {
            tell(player, "请加入团队并到阿玖的柜台交付补给。", ChatFormatting.RED);
            return;
        }
        long day = day(player);
        var progress = team.procurement;
        if (!progress.canDeliver(contract, day)) {
            tell(player, "团队本采购日已交付。" + untilNextDay(player) + "。", ChatFormatting.RED);
            return;
        }
        Item item = contractItem(contract);
        if (item == Items.AIR) {
            tell(player, "当前世界尚未加载这项委托需要的物品。", ChatFormatting.RED);
            return;
        }
        Inventory inventory = player.getInventory();
        if (count(inventory, item) < contract.amount()) {
            tell(player, "背包里的交付物资不足。", ChatFormatting.RED);
            return;
        }
        int earned = TownMarketMod.procurementRules().recordDelivery(progress, contract, day);
        if (earned > 0) {
            consume(inventory, item, contract.amount());
            team.addBalance(contract.payout());
            TownMarketMod.saveTeamData();
            tell(player, contract.title() + "已入库。团队贡献 +" + earned
                    + "，货款 +" + contract.payout() + "。", ChatFormatting.GREEN);
        }
    }

    static boolean assemble(ServerPlayer player) {
        if (!TownVisits.requireRegistration(player)) return false;
        observeMilestones(player);
        if (!atCounter(player) || !canAssemble(player)) {
            tell(player, "团队需达到 " + TownMarketMod.procurementRules().qualifications().terminalContribution()
                    + " 贡献并完成下界要塞里程碑，才能组装终端。", ChatFormatting.RED);
            return false;
        }
        Inventory inventory = player.getInventory();
        Item core = ModItems.TERMINAL_CORE.get();
        Item emerald = ModItems.EMERALD_BUNDLE.get();
        Item iron = ModItems.IRON_BUNDLE.get();
        if (count(inventory, core) < 1 || count(inventory, emerald) < 2 || count(inventory, iron) < 2) {
            tell(player, "需要终端主板 ×1、翡翠能源模块 ×2 和精铁框架 ×2。", ChatFormatting.RED);
            return false;
        }
        consume(inventory, core, 1);
        consume(inventory, emerald, 2);
        consume(inventory, iron, 2);
        MarketState team = team(player);
        ItemStack terminal = new ItemStack(ModItems.MARKET_TERMINAL.get());
        CompoundTag data = new CompoundTag();
        data.putString(TEAM_TAG, team.id);
        terminal.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        if (!inventory.add(terminal) && !terminal.isEmpty()) {
            player.drop(terminal, false, Prediction.SERVER_ONLY);
        }
        team.recordCrafted("townmarket910:market_terminal", 1);
        TownMarketMod.saveTeamData();
        TownChapter.recordTerminal(player);
        TownMarketMod.awardAdvancement(player, "root");
        tell(player, "终端组装完成，已绑定团队「" + team.name
                + "」。右键可远程访问市场，潜行右键可查看采购资格。", ChatFormatting.GREEN);
        return true;
    }

    private static boolean atCounter(ServerPlayer player) {
        return TownMarketMod.procurementEnabled() && VendorService.canTalk(player);
    }

    private static void tell(ServerPlayer player, String message, ChatFormatting color) {
        player.sendSystemMessage(Component.literal(message).withStyle(color));
    }

    private static int count(Inventory inventory, Item item) {
        int total = 0;
        for (ItemStack stack : inventory.getNonEquipmentItems()) {
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static void consume(Inventory inventory, Item item, int amount) {
        for (ItemStack stack : inventory.getNonEquipmentItems()) {
            if (stack.is(item)) {
                int removed = Math.min(amount, stack.getCount());
                stack.shrink(removed);
                amount -= removed;
                if (amount == 0) {
                    break;
                }
            }
        }
        inventory.setChanged();
    }
}
