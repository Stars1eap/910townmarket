package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MarketMenu extends TownMarketMenu {
    public static final String AJIU_STOCK_LORE = "阿玖库存：";
    private static final int CONTENT_SLOTS = 15;
    private static final int TAB_START = 35;
    private static final List<CategoryTab> TABS = MarketCatalog.groups().stream()
            .map(group -> new CategoryTab(
                    group.id(),
                    group.label(),
                    group.icon(),
                    List.copyOf(group.categories())
            ))
            .toList();

    private final ServerPlayer player;
    private final SimpleContainer container;
    private String category;
    private int page;
    private MarketPage pageView;
    private final boolean sellMode;
    private final TownCounter counter;
    private long ajiuDay;
    private List<Item> pageItems = List.of();
    private List<Item> cachedItems;
    private String query;
    private boolean hideLocked = true;
    private List<MarketCatalog.ModEntry> modPageEntries = List.of();
    private TradeFilter tradeFilter = TradeFilter.BOTH;

    private MarketMenu(
            int id,
            Inventory playerInventory,
            SimpleContainer container,
            ServerPlayer player,
            String category,
            int page,
            boolean sellMode,
            String query,
            TownCounter counter
    ) {
        super(id, playerInventory, container);
        this.player = player;
        this.container = container;
        this.category = normalizeCategory(category);
        this.page = Math.max(1, page);
        this.sellMode = sellMode;
        this.counter = counter;
        this.hideLocked = counter == null;
        this.query = query == null ? "" : query.trim();
        this.cachedItems = this.query.isBlank()
                ? MarketCatalog.itemsForGroup(player, this.category)
                : MarketCatalog.search(player, this.query);
        rebuild();
    }

    public static void open(ServerPlayer player, String category, int page, boolean sellMode) {
        open(player, category, page, sellMode, "");
    }

    public static void open(
            ServerPlayer player,
            String category,
            int page,
            boolean sellMode,
            String query
    ) {
        openInternal(player, category, page, sellMode, query, false, null);
    }

    public static void openSearchPrompt(ServerPlayer player) {
        openInternal(player, "all", 1, false, "", true, null);
    }

    static void openCounter(ServerPlayer player, TownCounter counter, boolean sellMode) {
        if (counter.canUse(player)) {
            TownMarketMod.rememberMarketView(player, "all", 1, "", counter);
        }
        openInternal(player, "all", 1, sellMode, "", false, counter);
    }

    static void refreshCounterTrade(ServerPlayer player) {
        if (player.containerMenu instanceof MarketMenu menu && menu.counter != null && menu.stillValid(player)) {
            menu.rebuild();
        }
    }

    static boolean refreshAjiuDay(ServerPlayer player) {
        if (player.containerMenu instanceof MarketMenu menu && menu.isAjiuShop() && menu.stillValid(player)
                && menu.ajiuDay != TownMarketMod.refreshAjiuStock(player).day()) {
            menu.rebuild();
            return true;
        }
        return false;
    }

    static void refreshAjiuStock(ServerPlayer player) {
        if (player.containerMenu instanceof MarketMenu menu && menu.isAjiuShop() && menu.stillValid(player)) {
            menu.rebuild();
        }
    }

    private boolean isAjiuShop() {
        return !sellMode && counter != null && counter.rotatesStock();
    }

    static TownCounter counterFor(ServerPlayer player) {
        return player.containerMenu instanceof MarketMenu menu ? menu.counter : null;
    }

    static void reopen(ServerPlayer player, String category, int page, String query, TownCounter counter) {
        openInternal(player, category, page, false, query, false, counter);
    }

    private static void openInternal(
            ServerPlayer player,
            String category,
            int page,
            boolean sellMode,
            String query,
            boolean focusSearch,
            TownCounter counter
    ) {
        if (counter == null ? !TownMarketMod.requireMarketBook(player) : !counter.canUse(player)) {
            if (counter != null) {
                player.sendSystemMessage(Component.literal("柜台交易需要有效的团队身份，请先创建或加入团队并与店主交谈。")
                        .withStyle(ChatFormatting.YELLOW));
            }
            return;
        }
        SimpleContainer container = new SimpleContainer(54);
        MarketState state = TownMarketMod.marketState(player);
        String suffix = query == null || query.isBlank() ? "" : " · 搜索·" + query;
        String stall = counter == null ? state.name : counter.rotatesStock() && !sellMode
                ? "阿玖的今日杂货" : counter.name() + "柜台";
        String title = "910菜市场 · " + stall
                + (sellMode ? " · 出售" : " · 购买")
                + suffix
                + (focusSearch ? "|focusSearch" : "");
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new MarketMenu(
                        id, inventory, container, player, category, page, sellMode, query, counter
                ),
                Component.literal(title)
        ));
    }

    public static void openSearch(ServerPlayer player, String query) {
        open(player, "all", 1, false, query);
    }

    static void updateLiveSearch(ServerPlayer player, String value) {
        if (player.containerMenu instanceof MarketMenu menu && !menu.sellMode) {
            menu.query = value == null ? "" : value.trim();
            menu.page = 1;
            menu.cachedItems = menu.query.isBlank()
                    ? MarketCatalog.itemsForGroup(player, menu.category)
                    : MarketCatalog.search(player, menu.query);
            menu.rebuild();
        }
    }

    static void setCategory(ServerPlayer player, String value) {
        if (player.containerMenu instanceof MarketMenu menu && !menu.sellMode) {
            menu.category = normalizeCategory(value);
            menu.query = "";
            menu.page = 1;
            menu.cachedItems = MarketCatalog.itemsForGroup(player, menu.category);
            menu.rebuild();
        }
    }

    static void toggleLockedFilter(ServerPlayer player) {
        if (player.containerMenu instanceof MarketMenu menu && !menu.sellMode) {
            menu.hideLocked = !menu.hideLocked;
            menu.page = 1;
            menu.rebuild();
        }
    }

    static void cycleTradeFilter(ServerPlayer player) {
        if (player.containerMenu instanceof MarketMenu menu && !menu.sellMode) {
            menu.tradeFilter = switch (menu.tradeFilter) {
                case BOTH -> TradeFilter.BUY;
                case BUY -> TradeFilter.SELL;
                case SELL -> TradeFilter.BOTH;
            };
            menu.page = 1;
            menu.rebuild();
        }
    }

    private void rebuild() {
        TownMarketMod.rollDay(player);
        if (isAjiuShop()) {
            ajiuDay = TownMarketMod.refreshAjiuStock(player).day();
        }
        int clearStart = sellMode ? 36 : 0;
        for (int slot = clearStart; slot < 54; slot++) {
            container.setItem(slot, ItemStack.EMPTY);
        }

        if (sellMode) {
            rebuildSellControls();
        } else {
            rebuildProducts();
            rebuildTabs();
            rebuildControls();
        }

        container.setItem(53, named(
                Items.BARRIER,
                "关闭",
                "退出 910菜市场。"
        ));
        container.setChanged();
        broadcastChanges();
    }

    private void rebuildProducts() {
        if (category.equals("mods")) {
            rebuildModIndex();
            return;
        }
        List<Item> visible = cachedItems.stream().filter(item -> {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            if (id == null || counter != null && !counter.stocks(id.toString())
                    || isAjiuShop() && !TownMarketMod.ajiuStock().listed(id.toString())) {
                return false;
            }
            boolean buy = TownMarketMod.canTrade(player, id.toString(), true, counter);
            boolean sell = TownMarketMod.canTrade(player, id.toString(), false, counter);
            if (query.isBlank() && hideLocked && !buy && !sell) {
                return false;
            }
            return switch (tradeFilter) {
                case BUY -> buy;
                case SELL -> sell;
                case BOTH -> true;
            };
        }).toList();
        pageItems = visible;
        updatePage(pageItems.size());
        for (int index = pageView.start(); index < pageView.end(); index++) {
            container.setItem(index - pageView.start(), displayStack(pageItems.get(index)));
        }
    }

    private void rebuildModIndex() {
        List<MarketCatalog.ModEntry> entries = MarketCatalog.modEntries(player);
        updatePage(entries.size());
        modPageEntries = entries.subList(pageView.start(), pageView.end());
        for (int index = 0; index < modPageEntries.size(); index++) {
            MarketCatalog.ModEntry entry = modPageEntries.get(index);
            container.setItem(index, named(
                    entry.icon(),
                    entry.label(),
                    "mod_id=" + entry.id(),
                    "已收录 " + entry.itemCount() + " 件商品",
                    "点击查看此 Mod 的阶段商品"
            ));
        }
    }

    private void updatePage(int total) {
        pageView = MarketPage.of(total, page, CONTENT_SLOTS);
        page = pageView.current();
    }

    private void rebuildTabs() {
        List<CategoryTab> visible = visibleTabs();
        for (int index = 0; index < visible.size(); index++) {
            CategoryTab tab = visible.get(index);
            boolean selected = tab.id.equals(category);
            boolean unlocked = isTabUnlocked(tab);
            List<String> lore = new ArrayList<>();
            lore.add(unlocked ? "点击切换分类" : "阶段未解锁，仍可查看商品与价格");
            if (!unlocked) {
                lore.add("解锁渠道：" + tabChannels(tab));
            }
            String name = (selected ? "▶ " : "") + (unlocked ? "" : "[锁] ") + tab.label;
            ItemStack stack = named(
                    tab.icon,
                    name,
                    unlocked ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY,
                    lore.toArray(String[]::new)
            );
            container.setItem(TAB_START + index, stack);
        }
    }

    private void rebuildControls() {
        MarketState state = TownMarketMod.marketState(player);
        String pageText = "当前 " + page + " / " + pageView.pages();
        container.setItem(43, named(Items.COMPASS, "回货架首页", "清除搜索、分类和筛选，回到第一页。"));
        if (counter == null) container.setItem(29, named(Items.RECOVERY_COMPASS, "返回终端", "查看账目、订单和镇务。"));
        container.setItem(44, named(Items.PAPER, "第 " + page + " / " + pageView.pages() + " 页",
                "共 " + pageView.total() + (category.equals("mods") ? " 个模组" : " 项商品")));
        container.setItem(45, named(
                Items.ARROW,
                "上一页",
                pageText, page <= 1 ? "没有上一页" : "点击翻页"
        ));
        container.setItem(46, named(
                Items.COMPASS,
                "搜索",
                "点击搜索框输入名称、模组 ID 或关键词。",
                "搜索只在当前页面完成，不需要输入命令。"
        ));
        container.setItem(47, named(
                Items.SPECTRAL_ARROW,
                "下一页",
                pageText, page >= pageView.pages() ? "没有下一页" : "点击翻页"
        ));

        List<String> stageLore = new ArrayList<>();
        stageLore.add("共享余额：" + money(state.balance));
        if (TownMarketMod.procurementEnabled()) {
            stageLore.add("全镇好感度 " + state.procurement.contribution() + " · 完成补给委托可提升");
            if (counter != null) {
                var pricing = TownMarketMod.procurementRules().pricing();
                stageLore.add("柜台折扣 " + pricing.counterBuyDiscountPercent() + "% · 回收加价 "
                        + pricing.counterSellBonusPercent() + "%（受价格上下限约束）");
            }
            if (isAjiuShop()) {
                stageLore.add("主世界午夜换货 · 全服共用库存");
            }
            if (TownMarketMod.procurementCatalogEmpty()) {
                stageLore.add("当前世界尚无采购商品。");
            }
        } else {
            stageLore.add("当前阶段：" + currentStage(state));
            stageLore.add("已解锁：" + state.unlockedChannels.stream()
                    .map(TownMarketMod::displayChannelName)
                    .sorted()
                    .reduce((left, right) -> left + "、" + right)
                    .orElse("无"));
        }
        container.setItem(48, named(
                Items.EXPERIENCE_BOTTLE,
                "团队：" + state.name,
                ChatFormatting.AQUA,
                stageLore.toArray(String[]::new)
        ));

        List<String> progress = TownMarketMod.nextStageConditions(player);
        List<String> progressLore = new ArrayList<>();
        if (progress.isEmpty()) {
            progressLore.add("所有已安装模组的阶段均已解锁");
        } else {
            progressLore.addAll(progress.stream().limit(6).toList());
            if (progress.size() > 6) {
                progressLore.add("还有 " + (progress.size() - 6) + " 项，点击打开物资任务指引查看");
            }
        }
        container.setItem(49, named(
                Items.KNOWLEDGE_BOOK,
                TownMarketMod.procurementEnabled() ? "采购公函" : "物资任务指引",
                ChatFormatting.YELLOW,
                progressLore.toArray(String[]::new)
        ));

        container.setItem(50, named(
                Items.HOPPER,
                "出售模式",
                "点击打开背包网格，直接选择要出售的物品。"
        ));
        container.setItem(51, named(
                Items.WRITABLE_BOOK,
                "910菜市场使用指南",
                "查看完整游玩流程、合成方式、阶段和团队操作。"
        ));
        if (player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            container.setItem(30, named(
                    Items.COMMAND_BLOCK,
                    "管理员操作中心",
                    "玩家、团队、阶段、余额、城镇定位、配置和危险操作。"
            ));
        }
        container.setItem(52, named(
                Items.HOPPER,
                hideLocked ? "筛选：仅显示已解锁" : "筛选：显示全部",
                hideLocked ? "点击后显示未解锁商品。" : "点击后隐藏未解锁商品。",
                query.isBlank() ? "搜索时会临时显示锁定的匹配商品。" : "搜索结果包含未解锁商品。"
        ));
        container.setItem(34, named(
                Items.GOLD_INGOT,
                "交易筛选：" + tradeFilter.label,
                "点击切换：买与卖 / 仅可买 / 仅可卖"
        ));
        container.setItem(31, named(
                Items.ITEM_FRAME,
                "领取购买物品",
                "领取已经送达的购买订单",
                "领取后放入背包；背包满时掉落在脚边"
        ));
        container.setItem(32, named(
                Items.PAPER,
                "查看订单",
                "查看待领取和已送达订单",
                "购买后物品先进入团队待领取列表"
        ));
        container.setItem(33, named(
                Items.NAME_TAG,
                "团队管理",
                "团队：" + state.name,
                "共享余额：" + money(state.balance),
                "修改队名、邀请玩家、查看成员"
        ));
    }

    private void rebuildSellControls() {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            container.setItem(slot, stack.isEmpty()
                    ? ItemStack.EMPTY
                    : sellDisplayStack(stack));
        }
        List<String> confirmLore = new ArrayList<>();
        confirmLore.add("点击背包网格中的物品打开数量确认");
        confirmLore.add("确认页可调整 1 个、8 个或整组");
        confirmLore.add("确认后由服务器重新校验价格、余额和物品");
        container.setItem(45, named(
                Items.EMERALD_BLOCK,
                "确认出售",
                confirmLore.toArray(String[]::new)
        ));
        container.setItem(46, named(
                Items.HOPPER,
                "卖全部背包",
                "点击后仍需再次确认",
                "只出售当前允许回收的物品"
        ));
        container.setItem(47, named(
                Items.CHEST,
                "返回购买",
                "切回商品分类界面。"
        ));
    }

    private ItemStack sellDisplayStack(ItemStack source) {
        ItemStack stack = source.copy();
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) {
            return stack;
        }
        List<Component> lines = new ArrayList<>();
        if (TownMarketMod.canTrade(player, id.toString(), false, counter)) {
            double unit = TownMarketMod.sellValue(
                    player,
                    TownMarketMod.marketState(player),
                    id.toString(),
                    stack.getMaxStackSize(),
                    1,
                    counter
            );
            lines.add(line("910 卖出：" + money(unit), ChatFormatting.GREEN));
            lines.add(line(
                    "今日团队卖出上限：" + TownMarketMod.remainingDailySellLimit(
                            player, id.toString()
                    ),
                    ChatFormatting.GOLD
            ));
        } else {
            lines.add(line("910菜市场不收购", ChatFormatting.RED));
        }
        stack.set(DataComponents.LORE, new ItemLore(lines));
        return stack;
    }

    private ItemStack displayStack(Item item) {
        ItemStack stack = item.getDefaultInstance().copy();
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        if (id == null) {
            return stack;
        }
        String itemId = id.toString();
        boolean preview = TownMarketMod.procurementEnabled();
        boolean unlocked = TownMarketMod.canTrade(player, itemId, true, counter);
        double buy = TownMarketMod.buyCost(player, itemId, stack.getMaxStackSize(), 1, counter);
        double sell = TownMarketMod.sellValue(player, TownMarketMod.marketState(player),
                itemId, stack.getMaxStackSize(), 1, counter);
        stack.set(DataComponents.CUSTOM_NAME,
                Component.literal(MarketLocalization.itemName(stack)));
        List<Component> lore = new ArrayList<>();
        MarketCatalog.Entry entry = TownMarketMod.catalogEntry(id.toString());
        String categoryLabel = entry == null
                ? "未分类"
                : MarketCatalog.categoryName(entry.category);
        String channelLabel = TownMarketMod.procurementEnabled() && entry != null
                ? TownMarketMod.procurementRules().stageLabel(entry.procurementStage) : itemChannels(id.toString());
        lore.add(line(
                "等级：" + TownMarketMod.itemTierLabel(id.toString())
                        + " · 分类：" + categoryLabel + " · 阶段：" + channelLabel,
                ChatFormatting.DARK_AQUA
        ));
        if (preview) {
            long buyLimit = TownMarketMod.remainingDailyBuyLimit(player, itemId, counter);
            if (buy > 0) {
                lore.add(line("910 买入：" + money(buy), unlocked ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
                if (isAjiuShop()) {
                    int stock = TownMarketMod.ajiuStock().remaining(itemId);
                    lore.add(line(AJIU_STOCK_LORE + stock, stock > 0 ? ChatFormatting.GOLD : ChatFormatting.RED));
                }
                lore.add(line("今日团队买入上限：" + buyLimit, ChatFormatting.GOLD));
            } else {
                lore.add(line("910 卖出：" + money(sell), ChatFormatting.YELLOW));
                lore.add(line("今日团队卖出上限：" + TownMarketMod.remainingDailySellLimit(player, itemId), ChatFormatting.GOLD));
                if (TownMarketMod.canTrade(player, itemId, false, counter)) {
                    lore.add(line("在出售页选择背包中的物品", ChatFormatting.GRAY));
                }
            }
            if (!unlocked && !TownMarketMod.canTrade(player, itemId, false, counter)) {
                int affinity = counter == null ? 0 : TownCounter.minimumAffinity(counter.role(), itemId);
                if (isAjiuShop() && entry != null && ProcurementRules.BASIC.equals(entry.procurementStage)) {
                    affinity = 20;
                }
                lore.add(line(affinity == 0 ? "未解锁 · 条件见采购公函" : "未解锁 · 城镇好感度需达到 "
                        + affinity + (affinity > 20 ? "，并开放相应商品阶段" : ""), ChatFormatting.GRAY));
            } else if (unlocked && buyLimit > 0) {
                lore.add(line("点击打开采购确认", ChatFormatting.GRAY));
                lore.add(line(buyDestination(player), ChatFormatting.DARK_GREEN));
            }
            stack.set(DataComponents.LORE, new ItemLore(lore));
            return stack;
        }
        lore.add(line("910 买入：" + money(buy), unlocked ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
        lore.add(line(
                TownMarketMod.canSellItem(player, id.toString())
                        ? "910 卖出：" + money(sell)
                        : "910菜市场不收购",
                ChatFormatting.YELLOW
        ));
        lore.add(line(
                "今日团队买入上限：" + TownMarketMod.remainingDailyBuyLimit(
                        player, id.toString()
                ),
                ChatFormatting.GOLD
        ));
        if (TownMarketMod.canSellItem(player, id.toString())) {
            lore.add(line(
                    "今日团队卖出上限：" + TownMarketMod.remainingDailySellLimit(
                            player, id.toString()
                    ),
                    ChatFormatting.GOLD
            ));
        }
        lore.add(line(
                "价格机制：基准价 + 分类趋势 + 团队成交供需，单日涨跌与价格上下限受控",
                ChatFormatting.DARK_GRAY
        ));
        if (unlocked) {
            lore.add(line("点击打开购买确认", ChatFormatting.GRAY));
            lore.add(line("确认页可调整数量与查看预估金额", ChatFormatting.AQUA));
            lore.add(line(buyDestination(player), ChatFormatting.DARK_GREEN));
        } else {
            lore.add(line("当前状态：未解锁", ChatFormatting.RED));
            lore.add(line("解锁渠道：" + channelLabel, ChatFormatting.GOLD));
            lore.add(line("在团队阶段页查看条件", ChatFormatting.GRAY));
        }
        stack.set(DataComponents.LORE, new ItemLore(lore));
        return stack;
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput input, Player clickedPlayer) {
        if (!(clickedPlayer instanceof ServerPlayer serverPlayer) || slotId < 0) {
            return;
        }

        if (sellMode) {
            return;
        }

        if (slotId < CONTENT_SLOTS) {
            if (category.equals("mods")) {
                if (slotId < modPageEntries.size()) {
                    String modId = modPageEntries.get(slotId).id();
                    serverPlayer.closeContainer();
                    TownMarketMod.runNextTick(
                            serverPlayer,
                            () -> openInternal(serverPlayer, "mod:" + modId, 1, false, "", false, counter)
                    );
                }
                return;
            }
            int absoluteIndex = pageView.start() + slotId;
            if (absoluteIndex >= pageItems.size()) {
                return;
            }
            Identifier id = BuiltInRegistries.ITEM.getKey(pageItems.get(absoluteIndex));
            if (id == null) {
                return;
            }
            if (!TownMarketMod.canTrade(serverPlayer, id.toString(), true, counter)) {
                if (TownMarketMod.procurementEnabled()) {
                    String message = TownMarketMod.canSellItem(serverPlayer, id.toString())
                            ? "这是回收物资，请到出售页选择背包中的物品。" : "请在采购公函中查看这项物资的开放条件。";
                    serverPlayer.sendSystemMessage(Component.literal(message).withStyle(ChatFormatting.YELLOW));
                    return;
                }
                serverPlayer.sendSystemMessage(Component.literal(
                        "该商品尚未解锁。解锁渠道：" + itemChannels(id.toString())
                ).withStyle(ChatFormatting.RED));
                return;
            }
            serverPlayer.sendSystemMessage(Component.literal(
                    "请在商品卡片上左键单击，调整数量后点击“确认购买”。"
            ).withStyle(ChatFormatting.YELLOW));
            return;
        }

        List<CategoryTab> visible = visibleTabs();
        if (slotId >= TAB_START && slotId < TAB_START + visible.size()) {
            CategoryTab tab = visible.get(slotId - TAB_START);
            query = "";
            category = tab.id;
            page = 1;
            cachedItems = MarketCatalog.itemsForGroup(serverPlayer, category);
            rebuild();
            return;
        }

        switch (slotId) {
            case 29 -> {
                if (counter == null) TerminalHomeMenu.open(serverPlayer);
            }
            case 43 -> {
                if (counter == null ? !TownMarketMod.requireMarketBook(serverPlayer) : !counter.canUse(serverPlayer)) return;
                var home = MarketBrowseHome.forCounter(counter != null);
                category = home.category();
                page = home.page();
                query = home.query();
                hideLocked = home.hideLocked();
                tradeFilter = TradeFilter.BOTH;
                cachedItems = MarketCatalog.itemsForGroup(serverPlayer, category);
                rememberCurrentView();
                rebuild();
            }
            case 45 -> {
                if (page > 1) {
                    page--;
                    rebuild();
                }
            }
            case 46 -> {
                serverPlayer.closeContainer();
                TownMarketMod.runNextTick(
                        serverPlayer,
                        () -> openInternal(serverPlayer, "all", 1, false, "", true, counter)
                );
            }
            case 47 -> {
                if (page < pageView.pages()) {
                    page++;
                    rebuild();
                }
            }
            case 34 -> {
                tradeFilter = switch (tradeFilter) {
                    case BOTH -> TradeFilter.BUY;
                    case BUY -> TradeFilter.SELL;
                    case SELL -> TradeFilter.BOTH;
                };
                page = 1;
                rebuild();
            }
            case 30 -> {
                if (!serverPlayer.permissions().hasPermission(
                        Permissions.COMMANDS_GAMEMASTER
                )) {
                    return;
                }
                rememberCurrentView();
                serverPlayer.closeContainer();
                TownMarketMod.runNextTick(
                        serverPlayer,
                        () -> MarketGuideMenu.openAdmin(serverPlayer)
                );
            }
            case 48, 49 -> {
                rememberCurrentView();
                serverPlayer.closeContainer();
                TownMarketMod.runNextTick(serverPlayer, () -> StageMenu.open(serverPlayer));
            }
            case 50 -> {
                rememberCurrentView();
                serverPlayer.closeContainer();
                TownMarketMod.runNextTick(
                        serverPlayer,
                        () -> openInternal(serverPlayer, category, 1, true, "", false, counter)
                );
            }
            case 32 -> {
                if (counter == null) TerminalHomeMenu.openOrders(serverPlayer);
            }
            case 51 -> {
                rememberCurrentView();
                serverPlayer.closeContainer();
                TownMarketMod.runNextTick(
                        serverPlayer,
                        () -> TownMarketMod.sendGuide(serverPlayer)
                );
            }
            case 52 -> {
                hideLocked = !hideLocked;
                page = 1;
                rebuild();
            }
            case 53 -> serverPlayer.closeContainer();
            default -> {
            }
        }
    }

    @Override
    public boolean clickMenuButton(Player clickedPlayer, int id) {
        if (clickedPlayer instanceof ServerPlayer serverPlayer) {
            clicked(id, 0, ContainerInput.PICKUP, serverPlayer);
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    void rememberCurrentView() {
        TownMarketMod.rememberMarketView(player, category, page, query, counter);
    }

    private boolean isTabUnlocked(CategoryTab tab) {
        MarketCatalog.Group group = MarketCatalog.group(tab.id);
        return group != null && MarketCatalog.isGroupUnlocked(player, group);
    }

    private List<CategoryTab> visibleTabs() {
        return TABS;
    }

    private static String tabChannels(CategoryTab tab) {
        MarketCatalog.Group group = MarketCatalog.group(tab.id);
        if (group == null) {
            return "基础市场";
        }
        return MarketCatalog.availableChannels(group).stream()
                .map(TownMarketMod::displayChannelName)
                .reduce((left, right) -> left + " / " + right)
                .orElse("基础市场");
    }

    private static String itemChannels(String itemId) {
        String specialChannel = TownMarketMod.specialItemChannel(itemId);
        if (!specialChannel.isBlank()) {
            return TownMarketMod.displayChannelName(specialChannel);
        }
        if (MarketPolicy.isStarterItem(itemId)) {
            return "基础物资";
        }
        String category = TownMarketMod.itemCategory(itemId);
        if ("building".equals(category) || "architecture".equals(category)) {
            return "基础建材";
        }
        if ("furniture".equals(category) || "furnishing".equals(category)) {
            return "家具装饰";
        }
        String channel = TownMarketMod.requiredChannel(category);
        return channel.isBlank() ? "基础市场" : TownMarketMod.displayChannelName(channel);
    }

    private String buyDestination(ServerPlayer player) {
        if (counter == null && TownMarketMod.aeConnected(player)) {
            return "交付：确认后立即进入已连接的 AE 网络";
        }
        MarketState state = TownMarketMod.marketState(player);
        if (state.mailboxDimension.isBlank()) {
            return "交付：确认后立即进入团队待领取列表";
        }
        return "交付：确认后立即进入待领取列表；可领取到背包或投递邮箱";
    }

    private static CategoryTab tabFor(String category) {
        for (CategoryTab tab : TABS) {
            if (tab.id.equals(category)) {
                return tab;
            }
        }
        return TABS.getFirst();
    }

    private static String normalizeCategory(String category) {
        String value = category == null ? "all" : category.toLowerCase(Locale.ROOT);
        if (value.equals("mods") || value.startsWith("mod:")) {
            return value;
        }
        String normalized = MarketCatalog.normalizeGroup(value);
        return TABS.stream().anyMatch(tab -> tab.id.equals(normalized)) ? normalized : "all";
    }

    private static String currentStage(MarketState state) {
        if (state.unlockedChannels.contains("legend")) {
            return "终局";
        }
        if (state.unlockedChannels.contains("end")) {
            return "末地";
        }
        if (state.unlockedChannels.contains("nether")) {
            return "下界";
        }
        if (state.unlockedChannels.contains("mining")) {
            return "矿工";
        }
        if (state.unlockedChannels.contains("farming")) {
            return "农庄";
        }
        if (state.unlockedChannels.contains("fishing")) {
            return "渔获";
        }
        return "起步";
    }

    private static ItemStack named(Item item, String name, String... lore) {
        return named(item, name, ChatFormatting.GOLD, lore);
    }

    private static ItemStack named(
            Item item,
            String name,
            ChatFormatting nameColor,
            String... lore
    ) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name)
                .withStyle(nameColor, ChatFormatting.BOLD));
        List<Component> lines = new ArrayList<>();
        for (String line : lore) {
            lines.add(line(line, ChatFormatting.GRAY));
        }
        stack.set(DataComponents.LORE, new ItemLore(lines));
        return stack;
    }

    private static Component line(String text, ChatFormatting color) {
        return Component.literal(text).withStyle(color);
    }

    static String money(double value) {
        return TownMarketMod.formatMoney(value);
    }

    @Override
    public boolean stillValid(Player player) {
        return player == this.player && !player.isRemoved() && (counter == null || counter.canUse(this.player));
    }

    private record CategoryTab(String id, String label, Item icon, List<String> categories) {
    }

    private enum TradeFilter {
        BOTH("买与卖"),
        BUY("仅可买"),
        SELL("仅可卖");

        private final String label;

        TradeFilter(String label) {
            this.label = label;
        }
    }
}

