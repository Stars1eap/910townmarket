package com.starsleap.townmarket;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.Map;

record TownCounter(Entity merchant, String role) {
    static final String CENTRAL = "vendor";
    private static final Map<String, Map<String, Integer>> STOCK = Map.of(
            "innkeeper", Map.of("bread", 20, "baked_potato", 20, "cooked_cod", 100,
                    "cooked_salmon", 100, "honey_bottle", 160),
            "baker", Map.of("bread", 20, "baked_potato", 100, "honey_bottle", 160),
            "fisher", Map.of("cooked_cod", 20, "cooked_salmon", 100, "packed_ice", 160,
                    "prismarine_shard", 160, "prismarine_crystals", 160),
            "blacksmith", Map.of("coal", 20, "copper_ingot", 100, "iron_ingot", 100,
                    "gold_ingot", 160, "redstone", 160, "ancient_debris", 320),
            "gardener", Map.of("oak_sapling", 20, "spruce_sapling", 20, "bone_meal", 100, "bone", 100),
            "quartermaster", Map.of("cobblestone", 20, "oak_log", 20, "spruce_log", 20,
                    "sand", 20, "glass", 100, "lantern", 100, "feather", 100),
            "priest", Map.of("rotten_flesh", 100, "spider_eye", 100, "glowstone_dust", 160,
                    "ghast_tear", 320),
            "guildmaster", Map.of("amethyst_shard", 160, "obsidian", 160, "ender_pearl", 320,
                    "shulker_shell", 320, "echo_shard", 320)
    );

    static boolean hasShop(String role) {
        return CENTRAL.equals(role) || STOCK.containsKey(role);
    }

    static int minimumAffinity(String role, String itemId) {
        if (CENTRAL.equals(role)) {
            return 0;
        }
        if (!itemId.startsWith("minecraft:")) {
            return -1;
        }
        var items = STOCK.get(role);
        return items == null ? -1 : items.getOrDefault(itemId.substring("minecraft:".length()), -1);
    }

    boolean canUse(ServerPlayer player) {
        return TownVisits.registered(player) && TownMarketMod.procurementEnabled() && hasShop(role) && merchant.isAlive()
                && player.level() == merchant.level() && player.distanceToSqr(merchant) <= 64
                && ProcurementService.team(player) != null && !ProcurementService.suspended(player);
    }

    boolean rotatesStock() {
        return CENTRAL.equals(role);
    }

    boolean stocks(String itemId) {
        return minimumAffinity(role, itemId) >= 0;
    }

    boolean unlocked(ServerPlayer player, String itemId, boolean buying) {
        if (!canUse(player) || !stocks(itemId)) {
            return false;
        }
        MarketState team = ProcurementService.team(player);
        var entry = TownMarketMod.catalogEntry(itemId);
        if (rotatesStock() && buying) {
            return TownMarketMod.ajiuStock().listed(itemId) && entry != null
                    && permitsAjiuPurchase(team.procurement.contribution(), entry.procurementStage,
                    TownMarketMod.isItemMarketUnlocked(player, itemId));
        }
        return entry != null && permitsStock(role, itemId, team.procurement.contribution(),
                entry.procurementStage, TownMarketMod.isItemMarketUnlocked(player, itemId));
    }

    static boolean permitsAjiuPurchase(long affinity, String stage, boolean marketUnlocked) {
        return ProcurementRules.BASIC.equals(stage) ? affinity >= 20 : marketUnlocked;
    }

    static boolean permitsStock(String role, String itemId, long affinity, String stage, boolean marketUnlocked) {
        int required = minimumAffinity(role, itemId);
        return required >= 0 && affinity >= required
                && (marketUnlocked || required == 20 && ProcurementRules.BASIC.equals(stage));
    }

    String name() {
        return CENTRAL.equals(role) ? "阿玖" : TownNpcServices.title(role);
    }
}
