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
    private int currentPage;

    private TownJournalMenu(int id, Inventory inventory, ServerPlayer player, int page) {
        super(id, inventory, new SimpleContainer(DISPLAY_SLOTS));
        this.player = player;
        showPage(page);
    }

    static void open(ServerPlayer player) {
        open(player, 14);
    }

    static void open(ServerPlayer player, int page) {
        player.openMenu(new SimpleMenuProvider((id, inventory, ignored) -> new TownJournalMenu(id, inventory, player, page),
                Component.literal("townmarket910:town_journal")));
    }

    private void showPage(int page) {
        currentPage = page;
        display.clearContent();
        switch (page) {
            case 11 -> entry(4, Items.WRITABLE_BOOK, "委托 · 城内", TownErrands.journalLine(player, "innkeeper"),
                    TownErrands.journalLine(player, "blacksmith"), TownErrands.journalLine(player, "quartermaster"));
            case 12 -> entry(4, Items.WRITABLE_BOOK, "委托 · 市场与北门", TownErrands.journalLine(player, "baker"),
                    TownErrands.journalLine(player, "gardener"), TownErrands.journalLine(player, "gatekeeper"));
            case 13 -> {
                var posts = TownNpcLoader.visitorPosts(player);
                String[] directions = java.util.stream.Stream.of("vendor", "innkeeper", "blacksmith", "quartermaster",
                                "baker", "gardener", "captain", "bridgekeeper", "lamplighter", "gatekeeper", "fisher")
                        .filter(posts::containsKey).map(role -> TownStory.destination(player, role)).toArray(String[]::new);
                entry(4, Items.COMPASS, "镇内去处", directions.length == 0
                        ? new String[]{"到访 910 菜市场后，这里会列出实际岗位。"} : directions);
            }
            case 14 -> entry(4, Items.BOOK, "初识 910", TownChapter.introduction(player).toArray(String[]::new));
            case 15 -> entry(4, Items.WRITABLE_BOOK, TownChapterDialogue.TITLE, TownChapter.journal(player).toArray(String[]::new));
            case 16 -> entry(4, Items.BOOK, SpecialFriend.STORY_TAB, SpecialFriend.page(player, page).toArray(String[]::new));
            case 17 -> entry(4, ModItems.INN_RIVERFISH_MEAL.get(), SpecialFriend.ORDERS_TAB, SpecialFriend.page(player, page).toArray(String[]::new));
            case 18 -> entry(4, Items.NAME_TAG, SpecialFriend.PEOPLE_TAB, SpecialFriend.page(player, page).toArray(String[]::new));
            default -> {
                String hint = TownStory.hint(player);
                entry(4, ModItems.NORTH_GATE_LANTERN.get(), TownStory.TITLE,
                        hint, TownStory.parcel(player), "职业委托可以在相应的店铺接取与交付。");
            }
        }
        entry(10, Items.LANTERN, "北门旧灯");
        entry(11, Items.WRITABLE_BOOK, "委托 · 城内");
        entry(12, Items.BREAD, "委托 · 市场与北门");
        entry(13, Items.COMPASS, "镇内去处");
        entry(14, Items.BOOK, "初识 910");
        entry(15, Items.WRITABLE_BOOK, TownChapterDialogue.TITLE);
        entry(16, Items.BOOK, SpecialFriend.STORY_TAB);
        entry(17, ModItems.INN_RIVERFISH_MEAL.get(), SpecialFriend.ORDERS_TAB);
        entry(18, Items.NAME_TAG, SpecialFriend.PEOPLE_TAB);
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

    void refreshChapter() { if (currentPage == 14 || currentPage == 15) showPage(currentPage); }

    @Override
    public boolean clickMenuButton(Player actor, int id) {
        if (actor != player || player.isRemoved()) {
            return false;
        }
        if (id == 53) {
            player.closeContainer();
            return true;
        }
        if (id < 10 || id > 18) {
            return false;
        }
        showPage(id);
        return true;
    }
}
