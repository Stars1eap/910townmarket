package com.starsleap.townmarket;

import appeng.api.config.Actionable;
import appeng.api.stacks.AEItemKey;
import appeng.me.helpers.PlayerSource;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Read-only display slots; the server extracts exact keys into the player's inventory. */
final class AeWarehouseMenu extends TownMarketMenu {
    private static final int PAGE_SIZE = 45;
    private final ServerPlayer player;
    private final AeIntegration.TerminalContext connection;
    private List<AEItemKey> keys;
    private int page;
    private String result = "点击一项取一组，受当前库存和背包容量限制。";

    private AeWarehouseMenu(int id, Inventory inventory, ServerPlayer player, AeIntegration.TerminalContext connection) {
        super(id, inventory, new SimpleContainer(DISPLAY_SLOTS));
        this.player = player;
        this.connection = connection;
        refreshKeys(connection);
        draw(connection);
    }

    static void open(ServerPlayer player, AeIntegration.TerminalContext connection) {
        player.openMenu(new SimpleMenuProvider((id, inv, ignored) -> new AeWarehouseMenu(id, inv, player, connection),
                Component.literal("910菜市场 · AE 仓库")));
    }

    private void refreshKeys(AeIntegration.TerminalContext live) {
        var found = new ArrayList<AEItemKey>();
        for (var entry : live.storage().getAvailableStacks())
            if (entry.getKey() instanceof AEItemKey key && entry.getLongValue() > 0) found.add(key);
        found.sort(Comparator.comparing((AEItemKey key) -> key.getId().toString())
                .thenComparing(key -> key.getDisplayName().getString()));
        keys = List.copyOf(found);
        page = Math.min(page, lastPage());
    }

    private int lastPage() { return Math.max(0, (keys.size() - 1) / PAGE_SIZE); }

    private void draw(AeIntegration.TerminalContext live) {
        display.clearContent();
        var catalog = live.storage().getAvailableStacks();
        for (int slot = 0; slot < PAGE_SIZE && page * PAGE_SIZE + slot < keys.size(); slot++) {
            var key = keys.get(page * PAGE_SIZE + slot);
            var stack = key.toStack(1);
            var lore = new ArrayList<>(stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
            lore.add(Component.literal(key.getId() + " · 库存 " + Math.max(0, catalog.get(key))));
            lore.add(Component.literal("取货不扣小镇币"));
            stack.set(DataComponents.LORE, new ItemLore(lore));
            display.setItem(slot, stack);
        }
        if (page > 0) display.setItem(45, icon(Items.ARROW.getDefaultInstance(), "上一页"));
        display.setItem(48, icon(Items.CLOCK.getDefaultInstance(), "刷新库存目录"));
        var summary = icon(Items.MAP.getDefaultInstance(), "第 " + (page + 1) + " / " + (lastPage() + 1) + " 页");
        summary.set(DataComponents.LORE, new ItemLore(List.of(Component.literal(connection.anchor().location()), Component.literal(result))));
        display.setItem(49, summary);
        if (page < lastPage()) display.setItem(52, icon(Items.ARROW.getDefaultInstance(), "下一页"));
        display.setItem(53, icon(Items.BARRIER.getDefaultInstance(), "关闭"));
        broadcastChanges();
    }

    private static ItemStack icon(ItemStack stack, String name) {
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    @Override
    public boolean clickMenuButton(Player actor, int slot) {
        if (actor != player || slot < 0 || slot >= DISPLAY_SLOTS) return false;
        if (slot == 53) { player.closeContainer(); return true; }
        var live = AeIntegration.liveDevice(player, connection);
        if (live == null) {
            player.closeContainer();
            player.sendSystemMessage(Component.literal("设备、网络或待对账记录已变化。没有取货，请检查后重开。"));
            return true;
        }
        if (slot < PAGE_SIZE && page * PAGE_SIZE + slot < keys.size()) take(live, keys.get(page * PAGE_SIZE + slot));
        else if (slot == 45 && page > 0) page--;
        else if (slot == 52 && page < lastPage()) page++;
        else if (slot == 48) refreshKeys(live);
        else return false;
        draw(live);
        return true;
    }

    private void take(AeIntegration.TerminalContext live, AEItemKey key) {
        var inv = player.getInventory();
        var one = key.toStack(1);
        int max = one.getMaxStackSize();
        int capacity = 0;
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE && capacity < max; slot++) {
            var stack = inv.getItem(slot);
            if (stack.isEmpty()) capacity += max;
            else if (ItemStack.isSameItemSameComponents(stack, one)) capacity += Math.max(0, max - stack.getCount());
        }
        if (capacity == 0) { result = "背包没有可用空间，未取货。"; return; }
        var source = new PlayerSource(player);
        long available = live.storage().extract(key, Math.min(max, capacity), Actionable.SIMULATE, source);
        if (available <= 0) { result = "该组件版本已无库存，未取货。"; return; }
        long moved = live.storage().extract(key, Math.min(available, Math.min(max, capacity)), Actionable.MODULATE, source);
        if (moved <= 0) { result = "库存已变化，未取货。"; return; }
        var stack = key.toStack((int) moved);
        inv.add(stack);
        if (!stack.isEmpty()) player.drop(stack, false, Prediction.SERVER_ONLY);
        inv.setChanged();
        result = "已取 " + moved + " × " + key.getDisplayName().getString() + "，未扣款。";
    }
}
