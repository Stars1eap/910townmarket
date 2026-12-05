package com.starsleap.townmarket;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;

public final class VendorShop {
    private static final List<Item> STARTER_GOODS = List.of(
            Blocks.OAK_LOG.asItem(),
            Blocks.SPRUCE_LOG.asItem(),
            Blocks.COBBLESTONE.asItem(),
            Blocks.STONE.asItem(),
            Blocks.SAND.asItem(),
            Blocks.GLASS.asItem(),
            Items.COAL,
            Items.RAW_IRON,
            Items.RAW_COPPER,
            Items.IRON_INGOT,
            Items.COPPER_INGOT,
            Items.APPLE,
            Items.BREAD,
            Items.WHEAT,
            Items.CARROT
    );

    private VendorShop() {
    }

    public static int size() {
        return STARTER_GOODS.size();
    }

    static Item item(int index) {
        return index < 0 || index >= STARTER_GOODS.size()
                ? Items.AIR
                : STARTER_GOODS.get(index);
    }

    static Item item(ServerPlayer player, int index) {
        List<Item> available = available(player);
        return index < 0 || index >= available.size() ? Items.AIR : available.get(index);
    }

    static ItemStack stack(int index) {
        Item item = item(index);
        return item == Items.AIR ? ItemStack.EMPTY : item.getDefaultInstance();
    }

    static ItemStack stack(ServerPlayer player, int index) {
        Item item = item(player, index);
        return item == Items.AIR ? ItemStack.EMPTY : item.getDefaultInstance();
    }

    static String id(int index) {
        Identifier id = BuiltInRegistries.ITEM.getKey(item(index));
        return id == null ? "" : id.toString();
    }

    static String id(ServerPlayer player, int index) {
        Identifier id = BuiltInRegistries.ITEM.getKey(item(player, index));
        return id == null ? "" : id.toString();
    }

    static List<Item> available(ServerPlayer player) {
        double progress = player == null ? 0.0 : TownMarketMod.vendorProgress(player);
        int count = Math.min(
                STARTER_GOODS.size(),
                VendorReputation.dailyStockCount(progress)
        );
        long day = player == null || player.level().getServer() == null
                ? 0L
                : player.level().getServer().overworld().getGameTime() / 24000L;
        String team = player == null
                ? TeamStore.DEFAULT_TEAM_ID
                : TownMarketMod.marketState(player).id;
        int seed = Long.hashCode(day * 31L + team.hashCode());
        Set<Item> selected = new LinkedHashSet<>();
        for (int offset = 0; offset < STARTER_GOODS.size() * 2
                && selected.size() < count; offset++) {
            int index = Math.floorMod(seed + offset * 7, STARTER_GOODS.size());
            selected.add(STARTER_GOODS.get(index));
        }
        return List.copyOf(selected);
    }
}
