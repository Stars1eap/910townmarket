package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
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
    private static final int CONTENT_SLOTS = 15;
    private static final int TAB_START = 35;
    private static final List<CategoryTab> TABS = MarketCatalog.GROUPS.stream()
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
    private final boolean sellMode;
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
            String query
    ) {
        super(id, playerInventory, container);
        this.player = player;
        this.container = container;
        this.category = normalizeCategory(category);
        this.page = Math.max(1, page);
        this.sellMode = sellMode;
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
        openInternal(player, category, page, sellMode, query, false);
    }

    public static void openSearchPrompt(ServerPlayer player) {
        openInternal(player, "all", 1, false, "", true);
    }

    private static void openInternal(
            ServerPlayer player,
            String category,
            int page,
            boolean sellMode,
            String query,
            boolean focusSearch
    ) {
        if (!TownMarketMod.requireMarketBook(player)) {
            return;
        }
        SimpleContainer container = new SimpleContainer(54);
        MarketState state = TownMarketMod.marketState(player);
        String suffix = query == null || query.isBlank() ? "" : " · 搜索·" + query;
        String title = "910菜市场 · " + state.name
                + (sellMode ? " · 出售" : " · 购买")
                + suffix
                + (focusSearch ? "|focusSearch" : "");
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new MarketMenu(
                        id, inventory, container, player, category, page, sellMode, query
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
        List<Item> visible = cachedItems;
        if (query.isBlank()) {
            visible = cachedItems.stream()
                    .filter(item -> {
                        Identifier id = BuiltInRegistries.ITEM.getKey(item);
                        if (id == null) {
                            return false;
                        }
                        if (hideLocked && !TownMarketMod.canBuyItem(player, id.toString())) {
                            return false;
                        }
                        return switch (tradeFilter) {
                            case BUY -> TownMarketMod.canBuyItem(player, id.toString());
                            case SELL -> TownMarketMod.canSellItem(player, id.toString());
                            case BOTH -> true;
                        };
                    })
                    .toList();
        }
        pageItems = visible;
        int pages = Math.max(1, (pageItems.size() + CONTENT_SLOTS - 1) / CONTENT_SLOTS);
        page = Math.min(page, pages);
        int start = (page - 1) * CONTENT_SLOTS;
        int end = Math.min(pageItems.size(), start + CONTENT_SLOTS);
        for (int index = start; index < end; index++) {
            container.setItem(index - start, displayStack(pageItems.get(index)));
        }
    }

    private void rebuildModIndex() {
        List<MarketCatalog.ModEntry> entries = MarketCatalog.modEntries(player);
        int pages = Math.max(1, (entries.size() + CONTENT_SLOTS - 1) / CONTENT_SLOTS);
        page = Math.min(page, pages);
        int start = (page - 1) * CONTENT_SLOTS;
        int end = Math.min(entries.size(), start + CONTENT_SLOTS);
        modPageEntries = entries.subList(start, end);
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
        int pages = Math.max(1, (pageItems.size() + CONTENT_SLOTS - 1) / CONTENT_SLOTS);
        MarketState state = TownMarketMod.marketState(player);
        container.setItem(45, named(
                Items.ARROW,
                "上一页",
                "当前 " + page + "/" + pages
        ));
        container.setItem(46, named(
                Items.COMPASS,
                "搜索",
                "点击后输入名称、模组 ID 或关键词。",
                "/910 townmarket search 鱼"
        ));
        container.setItem(47, named(
                Items.SPECTRAL_ARROW,
                "下一页",
                "当前 " + page + "/" + pages
        ));

        List<String> stageLore = new ArrayList<>();
        stageLore.add("共享余额：" + money(state.balance));
        stageLore.add("当前阶段：" + currentStage(state));
        stageLore.add("已解锁：" + state.unlockedChannels.stream()
                .map(TownMarketMod::displayChannelName)
                .sorted()
                .reduce((left, right) -> left + "、" + right)
                .orElse("无"));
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
                progressLore.add("还有 " + (progress.size() - 6) + " 项，使用 /910 townmarket unlocks");
            }
        }
        container.setItem(49, named(
                Items.KNOWLEDGE_BOOK,
                "物资任务指引",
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
                    "玩家、团队、阶段、余额、前哨、配置和危险操作。"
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
                "领取订单",
                "领取已经送达的购买订单",
                "/910 townmarket collect"
        ));
        container.setItem(32, named(
                Items.PAPER,
                "查看订单",
                "查看待送达和已送达订单",
                "/910 townmarket orders"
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
        if (TownMarketMod.canSellItem(player, id.toString())) {
            double unit = PreparedFoodRecipes.sellValue(
                    player,
                    TownMarketMod.marketState(player),
                    id.toString(),
                    stack.getMaxStackSize(),
                    1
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
        boolean unlocked = TownMarketMod.canBuyItem(player, id.toString());
        double buy = TownMarketMod.buyCost(
                player,
                id.toString(),
                stack.getMaxStackSize(),
                1
        );
        double sell = PreparedFoodRecipes.sellValue(
                player,
                TownMarketMod.marketState(player),
                id.toString(),
                stack.getMaxStackSize(),
                1
        );
        stack.set(DataComponents.CUSTOM_NAME,
                Component.literal(MarketLocalization.itemName(stack)));
        List<Component> lore = new ArrayList<>();
        MarketCatalog.Entry entry = TownMarketMod.catalogEntry(id.toString());
        String categoryLabel = entry == null
                ? "未分类"
                : MarketCatalog.categoryName(entry.category);
        String channelLabel = itemChannels(id.toString());
        lore.add(line(
                "等级：" + TownMarketMod.itemTierLabel(id.toString())
                        + " · 分类：" + categoryLabel + " · 阶段：" + channelLabel,
                ChatFormatting.DARK_AQUA
        ));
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
            lore.add(line("解锁渠道：" + itemChannels(id.toString()), ChatFormatting.GOLD));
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
                            () -> open(serverPlayer, "mod:" + modId, 1, false)
                    );
                }
                return;
            }
            int absoluteIndex = (page - 1) * CONTENT_SLOTS + slotId;
            if (absoluteIndex >= pageItems.size()) {
                return;
            }
            Identifier id = BuiltInRegistries.ITEM.getKey(pageItems.get(absoluteIndex));
            if (id == null) {
                return;
            }
            if (!TownMarketMod.canBuyItem(serverPlayer, id.toString())) {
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
            case 45 -> {
                if (page > 1) {
                    page--;
                    rebuild();
                }
            }
            case 46 -> {
                serverPlayer.closeContainer();
                serverPlayer.sendSystemMessage(Component.literal(
                        "点击这里输入搜索词：/910 townmarket search "
                ).withStyle(style -> style
                        .withColor(ChatFormatting.AQUA)
                        .withClickEvent(new ClickEvent.SuggestCommand(
                                "/910 townmarket search "
                        ))));
            }
            case 47 -> {
                int pages = Math.max(1, (pageItems.size() + CONTENT_SLOTS - 1) / CONTENT_SLOTS);
                if (page < pages) {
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
                        () -> open(serverPlayer, category, 1, true)
                );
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
        TownMarketMod.rememberMarketView(player, category, page, query);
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

    private static String buyDestination(ServerPlayer player) {
        if (TownMarketMod.aeConnected(player)) {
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

    private static String money(double value) {
        return TownMarketMod.formatMoney(value);
    }

    @Override
    public boolean stillValid(Player player) {
        return !player.isRemoved();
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

