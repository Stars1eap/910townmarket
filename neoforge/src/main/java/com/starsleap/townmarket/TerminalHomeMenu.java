package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.Arrays;

/** Remote terminal navigation. Counter transactions stay in their own menu and permissions. */
final class TerminalHomeMenu extends TownMarketMenu {
    private static final int ORDERS_PER_PAGE = 6;
    private final ServerPlayer owner;
    private boolean orders;
    private int orderPage = 1;

    private TerminalHomeMenu(int id, Inventory inventory, ServerPlayer owner, boolean orders) {
        super(id, inventory, new SimpleContainer(DISPLAY_SLOTS));
        this.owner = owner;
        this.orders = orders;
        rebuild();
    }

    static void open(ServerPlayer player) { open(player, false); }
    static void openOrders(ServerPlayer player) { open(player, true); }

    private static void open(ServerPlayer player, boolean orders) {
        if (!TownMarketMod.requireMarketBook(player)) return;
        player.openMenu(new SimpleMenuProvider((id, inventory, ignored) -> new TerminalHomeMenu(id, inventory, player, orders),
                Component.literal("townmarket910:terminal_home")));
    }

    private void rebuild() {
        display.clearContent();
        MarketState state = TownMarketMod.marketState(owner);
        if (orders) {
            var page = MarketPage.of(state.orders.size(), orderPage, ORDERS_PER_PAGE);
            orderPage = page.current();
            var lines = new ArrayList<String>();
            if (state.orders.isEmpty()) lines.add("暂无待领取订单。");
            else {
                lines.add("第 " + orderPage + " / " + page.pages() + " 页 · 团队待收货");
                for (int i = page.start(); i < page.end(); i++) {
                    var order = state.orders.get(i);
                    lines.add(TownMarketMod.stackName(order.itemId) + " × " + order.count);
                }
                entry(17, Items.ITEM_FRAME, "领取到背包");
                if (orderPage > 1) entry(16, Items.ARROW, "上一页");
                if (orderPage < page.pages()) entry(18, Items.ARROW, "下一页");
            }
            entry(4, Items.PAPER, "待收订单", lines.toArray(String[]::new));
            entry(10, Items.COMPASS, "返回总览");
        } else {
            entry(4, Items.WRITABLE_BOOK, "终端总览", "队伍 · " + state.name,
                    "共享余额 · " + MarketMenu.money(state.balance), "待收订单 · " + state.orders.size() + " 笔",
                    "货架、团队和镇务记录独立查看，切页不会重置现有数据。");
            entry(10, Items.CHEST, "采购货架");
            entry(11, Items.PAPER, "待收订单");
            entry(12, Items.NAME_TAG, "团队管理");
            entry(13, Items.BOOK, "镇务手册");
            entry(14, Items.WRITABLE_BOOK, "采购资格");
            if (SpecialFriend.active(owner)) entry(15, Items.LANTERN, "Friend 夜市");
        }
        display.setChanged();
        broadcastChanges();
    }

    private void entry(int slot, Item item, String title, String... lines) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(title).withStyle(ChatFormatting.GOLD));
        stack.set(DataComponents.LORE, new ItemLore(Arrays.stream(lines).<Component>map(Component::literal).toList()));
        display.setItem(slot, stack);
    }

    @Override public boolean clickMenuButton(Player actor, int id) {
        if (actor != owner || owner.isRemoved()) return false;
        if (id == 53) { owner.closeContainer(); return true; }
        if (displayItem(display, id).isEmpty() || !TownMarketMod.requireMarketBook(owner)) return false;
        if (orders) {
            switch (id) {
                case 10 -> orders = false;
                case 16 -> orderPage--;
                case 17 -> TownMarketMod.collectOrders(owner);
                case 18 -> orderPage++;
                default -> { return false; }
            }
            rebuild();
            return true;
        }
        switch (id) {
            case 10 -> MarketMenu.open(owner, "all", 1, false);
            case 11 -> { orders = true; orderPage = 1; rebuild(); }
            case 12 -> TeamManageMenu.open(owner);
            case 13 -> TownJournalMenu.open(owner);
            case 14 -> { if (TownMarketMod.procurementEnabled()) ProcurementMenu.open(owner, false); else StageMenu.open(owner); }
            case 15 -> TownJournalMenu.openFriend(owner);
            default -> { return false; }
        }
        return true;
    }
}
