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
    private String claimResult;

    private TownJournalMenu(int id, Inventory inventory, ServerPlayer player, int page) {
        super(id, inventory, new SimpleContainer(DISPLAY_SLOTS));
        this.player = player;
        showPage(page);
    }

    static void open(ServerPlayer player) {
        open(player, 14);
    }

    static void open(ServerPlayer player, int page) {
        if (!TownVisits.requireRegistration(player)) return;
        player.openMenu(new SimpleMenuProvider((id, inventory, ignored) -> new TownJournalMenu(id, inventory, player, page),
                Component.literal("townmarket910:town_journal")));
    }

    static void openFriend(ServerPlayer player) {
        if (SpecialFriend.active(player)) open(player, 16);
    }

    private static final int CIVIC_WORK_PAGE = 19;
    private static final String CIVIC_WORK_TITLE = "镇民委托";

    private void showPage(int page) {
        if (page >= 16 && page <= 18 && !SpecialFriend.active(player)) page = 14;
        currentPage = page;
        display.clearContent();
        if (page >= 16 && page <= 18) {
            showSpecial(page);
            return;
        }
        switch (page) {
            case 11 -> errands("委托 · 城内", "innkeeper", "blacksmith", "quartermaster", "priest", "steward",
                    "guildmaster", "airship", "clerk");
            case 12 -> errands("委托 · 市场与城门", "baker", "gardener", "gatekeeper", "town_patrol",
                    "captain", "fisher", "bridgekeeper", "lamplighter");
            case 13 -> {
                var posts = TownNpcLoader.visitorPosts(player);
                String[] directions = java.util.stream.Stream.of("vendor", "innkeeper", "blacksmith", "quartermaster",
                                "baker", "gardener", "captain", "bridgekeeper", "lamplighter", "gatekeeper", "fisher")
                        .filter(posts::containsKey).map(role -> TownStory.destination(player, role)).toArray(String[]::new);
                entry(4, Items.COMPASS, "镇内去处", directions.length == 0
                        ? new String[]{"到访 910 菜市场后，这里会列出实际岗位。"} : directions);
            }
            case CIVIC_WORK_PAGE -> {
                var lines = new java.util.ArrayList<>(TownWorkOrders.journal(player));
                if (SpecialFriend.active(player)) lines.add("想接着供货？打开 Friend 页查夜市条件、订单和收据。");
                entry(4, Items.PAPER, CIVIC_WORK_TITLE, lines.toArray(String[]::new));
            }
            case 14 -> entry(4, Items.BOOK, "初识 910", TownChapter.introduction(player).toArray(String[]::new));
            case 15 -> entry(4, Items.WRITABLE_BOOK, TownChapterDialogue.TITLE, TownChapter.journal(player).toArray(String[]::new));
            default -> {
                String hint = TownStory.hint(player);
                entry(4, ModItems.NORTH_GATE_LANTERN.get(), TownStory.TITLE,
                        hint, TownStory.parcel(player), "职业委托可以在相应的店铺接取与交付。");
            }
        }
        entry(10, Items.LANTERN, "北门旧灯");
        entry(11, Items.WRITABLE_BOOK, "委托 · 城内");
        entry(12, Items.BREAD, "委托 · 市场与城门");
        entry(13, Items.COMPASS, "镇内去处");
        entry(14, Items.BOOK, "初识 910");
        entry(15, Items.WRITABLE_BOOK, TownChapterDialogue.TITLE);
        if (SpecialFriend.active(player)) entry(16, Items.BOOK, localized("entry"), List.of());
        entry(18, Items.PAPER, CIVIC_WORK_TITLE);
        display.setChanged();
        broadcastChanges();
    }

    private void errands(String title, String... roles) {
        var posts = TownNpcLoader.currentPosts(player.level().getServer().overworld());
        var lines = Arrays.stream(roles).filter(posts::containsKey)
                .map(role -> TownErrands.journalLine(player, role)).toArray(String[]::new);
        entry(4, Items.WRITABLE_BOOK, title, lines.length == 0
                ? new String[]{"到访城镇后，这里会显示实际可接取的职业委托。"} : lines);
    }

    private void showSpecial(int page) {
        Item[] icons = {Items.BOOK, ModItems.INN_RIVERFISH_MEAL.get(), Items.NAME_TAG};
        String[] keys = {"story", "orders", "people"};
        var lines = new java.util.ArrayList<>(SpecialFriend.page(player, page));
        if (claimResult != null) lines.add(0, Component.literal(claimResult));
        lines.addAll(ServerStory.journal(player, page).stream().map(Component::literal).toList());
        entry(4, icons[page - 16], localized("page." + keys[page - 16]), lines);
        entry(15, Items.COMPASS, localized("back"), List.of());
        for (int i = 0; i < keys.length; i++) entry(16 + i, icons[i], localized("tab." + keys[i]), List.of());
        if (SpecialFriend.hasPendingReward(player)) entry(19, Items.PAPER, localized("claim"), List.of());
        if (page == 17 && ServerStory.canLookup(player)) {
            if (TownMarketMod.aeAvailable()) entry(20, Items.SPYGLASS, "查 AE 仓", "按注册 ID 与精确组件查询背包及终端连接的 AE 仓");
            entry(22, Items.CHEST, "查背包", "不访问 AE 网络 · 纯 910 与未连接 AE 的玩家都可用");
        }
        var exhibit = page == 17 ? ServerStory.exhibit(player) : null;
        if (exhibit != null) entry(13, exhibit.item(), "展台 · " + exhibit.title(), exhibit.lines().toArray(String[]::new));
        if (page == 17 && ServerStory.canClaimOpening(player)) entry(21, Items.PAPER, "领开市纪念货签", "每位玩家领取一次");
        display.setChanged();
        broadcastChanges();
    }

    private static Component localized(String key) {
        return Component.translatable("townmarket910.special.journal." + key);
    }

    private void entry(int slot, Item item, Component title, List<Component> details) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, title.copy().withStyle(ChatFormatting.GOLD));
        stack.set(DataComponents.LORE, new ItemLore(details));
        display.setItem(slot, stack);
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
        boolean inSpecial = currentPage >= 16 && currentPage <= 18;
        if (id == 21 && currentPage == 17 && ServerStory.canClaimOpening(player)) {
            claimResult = ServerStory.claimOpening(player);
            showPage(17);
            return true;
        }
        if ((id == 22 || id == 20 && TownMarketMod.aeAvailable()) && currentPage == 17 && ServerStory.canLookup(player)) {
            claimResult = ServerStory.lookup(player, id == 22);
            showPage(17);
            return true;
        }
        if (id == 19 && inSpecial && SpecialFriend.hasPendingReward(player)) {
            claimResult = SpecialFriend.claimReward(player);
            showPage(17);
            return true;
        }
        if (inSpecial && id == 15) {
            claimResult = null;
            showPage(14);
            return true;
        }
        if (id == 16 && !inSpecial && SpecialFriend.active(player)) {
            showPage(SpecialFriend.lastPage(player));
            return true;
        }
        if (inSpecial && id >= 16 && id <= 18) {
            claimResult = null;
            SpecialFriend.rememberPage(player, id);
            showPage(id);
            return true;
        }
        if (!inSpecial && id == 18) {
            showPage(CIVIC_WORK_PAGE);
            return true;
        }
        if (inSpecial || id < 10 || id > 15) {
            return false;
        }
        showPage(id);
        return true;
    }
}
