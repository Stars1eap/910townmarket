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

import java.util.Arrays;
import java.util.List;

final class TownJournalMenu extends TownMarketMenu {
    private final ServerPlayer player;

    private TownJournalMenu(int id, Inventory inventory, ServerPlayer player) {
        super(id, inventory, new SimpleContainer(DISPLAY_SLOTS));
        this.player = player;
        showPage(10);
    }

    static void open(ServerPlayer player) {
        player.openMenu(new SimpleMenuProvider((id, inventory, ignored) -> new TownJournalMenu(id, inventory, player),
                Component.literal("townmarket910:town_journal")));
    }

    private void showPage(int page) {
        display.clearContent();
        switch (page) {
            case 11 -> entry(4, Items.WRITABLE_BOOK, "委托 · 城内", TownErrands.journalLine(player, "innkeeper"),
                    TownErrands.journalLine(player, "blacksmith"), TownErrands.journalLine(player, "quartermaster"));
            case 12 -> entry(4, Items.WRITABLE_BOOK, "委托 · 市场与北门", TownErrands.journalLine(player, "baker"),
                    TownErrands.journalLine(player, "gardener"), TownErrands.journalLine(player, "gatekeeper"));
            case 13 -> entry(4, Items.COMPASS, "镇内去处", "交易厅 · 集市正北，阿九在柜台后。",
                    "旅店在交易厅西边，铁匠铺在东边。", "粮仓在东南，面包房和樱花庭院在市场南边。",
                    "伊森在北门内侧。沿门外土路可到附近农庄。");
            default -> {
                String hint = TownStory.hint(player);
                entry(4, Items.LANTERN, TownStory.TITLE,
                        hint == null ? "去交易厅找阿九，问他北门为什么迟迟没有开市。" : hint,
                        "职业委托可以在相应的店铺接取与交付。");
            }
        }
        entry(10, Items.LANTERN, "北门旧灯");
        entry(11, Items.WRITABLE_BOOK, "委托 · 城内");
        entry(12, Items.BREAD, "委托 · 市场与北门");
        entry(13, Items.COMPASS, "镇内去处");
        display.setChanged();
        broadcastChanges();
    }

    private void entry(int slot, Item item, String title, String... lines) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(title).withStyle(ChatFormatting.GOLD));
        List<Component> details = Arrays.stream(lines).map(line -> (Component) Component.literal(line)).toList();
        stack.set(DataComponents.LORE, new ItemLore(details));
        display.setItem(slot, stack);
    }

    @Override
    public boolean clickMenuButton(Player actor, int id) {
        if (actor != player || player.isRemoved()) {
            return false;
        }
        if (id == 53) {
            player.closeContainer();
            return true;
        }
        if (id < 10 || id > 13) {
            return false;
        }
        showPage(id);
        return true;
    }
}
