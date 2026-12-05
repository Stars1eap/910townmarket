package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.server.level.ServerPlayer;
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

public final class MarketGuideMenu extends TownMarketMenu {
    private static final int[] ENTRY_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
    };

    private static final List<Page> PLAYER_PAGES = List.of(
            new Page("开始使用", List.of(
                    new Entry("/910 townmarket", "打开菜市场（需要背包中的实体终端）", Items.EMERALD),
                    new Entry("/910 guide", "返回这份使用指南", Items.WRITABLE_BOOK),
                    new Entry("/910 team", "打开团队中心，查看身份和共享余额", Items.NAME_TAG),
                    new Entry("/910 team create <名称>", "输入名称并创建新的共享团队", Items.SHIELD)
            )),
            new Page("买卖与搜索", List.of(
                    new Entry("/910 townmarket search <关键词>", "直接进入市场搜索栏，按名称、ID、拼音或首字母搜索", Items.COMPASS),
                    new Entry("/910 townmarket sell hand", "打开出售页，按物品调整数量后二次确认", Items.GOLDEN_CARROT),
                    new Entry("/910 townmarket orders", "查看团队全部待领取订单和交付去向", Items.PAPER),
                    new Entry("/910 townmarket collect", "把团队订单一次性领取到背包", Items.CHEST),
                    new Entry("/910 townmarket unlocks", "打开物资任务指引，查看当前阶段与解锁条件", Items.CLOCK),
                    new Entry("/910 townmarket ae status", "检查 AE 无线终端连接、网络和供电状态", Items.ENDER_EYE)
            )),
            new Page("合成、配送与皮肤", List.of(
                    new Entry("1. 910终端主板", "菱形图案：钻石居中，左右紫水晶，上方末影珍珠，下方书本", Items.ENDER_EYE),
                    new Entry("2. 翡翠能源模块", "工整十字：四角绿宝石，金锭居中", Items.EMERALD),
                    new Entry("3. 精铁结构框架 ×2", "工整十字：四角铁锭，金锭居中；共制作2个", Items.IRON_INGOT),
                    new Entry("4. 组装910菜市场终端", "十字结构：主板居中，上下能源模块，左右精铁框架", Items.CRAFTING_TABLE),
                    new Entry("工作台：910菜市场使用指南", "书本居中，四向金锭，形成整齐的十字书封", Items.BOOK),
                    new Entry("/910 townmarket mailbox bind", "看向箱子或木桶，绑定团队公共收货邮箱", Items.BARREL),
                    new Entry("/910 townmarket mailbox deliver", "把待领取订单送到已绑定且有红石信号的公共邮箱", Items.HOPPER)
            ))
    );

    private static final Page ADMIN_PAGE = new Page("管理员命令", List.of(
            new Entry("/910 admin status", "查看市场状态、渠道和订单数", Items.COMMAND_BLOCK),
            new Entry("/910 admin access grant <玩家>", "授予当前存档访问权；撤销时把 grant 改为 revoke", Items.EMERALD_BLOCK),
            new Entry("/910 admin guide <玩家>", "向指定在线玩家打开管理员指南", Items.WRITABLE_BOOK),
            new Entry("/910 admin unlock <渠道>", "解锁全服团队渠道", Items.EMERALD),
            new Entry("/910 admin relock <渠道>", "撤销全服团队渠道", Items.COAL),
            new Entry("/910 admin balance set <数值>", "设置默认团队共享余额", Items.GOLD_INGOT),
            new Entry("/910 admin balance <团队> set <数值>", "设置指定团队共享余额", Items.GOLD_BLOCK),
            new Entry("/910 admin resetprices", "重置价格与供需基线", Items.REPEATER),
            new Entry("/910 admin catalog sync", "同步新安装模组的商品目录", Items.BOOKSHELF),
            new Entry("/910 admin config reload", "重载阶段、经济与商品配置", Items.REDSTONE_LAMP)
    ));

    private final ServerPlayer player;
    private final SimpleContainer container;
    private final int page;
    private final boolean adminPage;

    private MarketGuideMenu(
            int id,
            Inventory inventory,
            SimpleContainer container,
            ServerPlayer player,
            int page,
            boolean adminPage
    ) {
        super(id, inventory, container);
        this.player = player;
        this.container = container;
        this.adminPage = adminPage;
        this.page = adminPage ? 0 : Math.max(0, Math.min(page, PLAYER_PAGES.size() - 1));
        rebuild();
    }

    public static void open(ServerPlayer player, int page) {
        SimpleContainer container = new SimpleContainer(54);
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new MarketGuideMenu(
                        id,
                        inventory,
                        container,
                        player,
                        page,
                        false
                ),
                Component.literal(
                        "910菜市场使用指南|rows=" + PLAYER_PAGES.get(
                                Math.max(0, Math.min(page, PLAYER_PAGES.size() - 1))
                        ).entries.size()
                )
        ));
    }

    static void openAdmin(ServerPlayer player) {
        if (!player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            player.sendSystemMessage(Component.literal("只有服务器管理员可以查看 OP 命令指南。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        SimpleContainer container = new SimpleContainer(54);
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new MarketGuideMenu(
                        id,
                        inventory,
                        container,
                        player,
                        0,
                        true
                ),
                Component.literal(
                        "910菜市场使用指南 · 管理员|rows=" + ADMIN_PAGE.entries.size()
                )
        ));
    }

    private void rebuild() {
        for (int slot = 0; slot < 54; slot++) {
            container.setItem(slot, ItemStack.EMPTY);
        }

        Page current = adminPage ? ADMIN_PAGE : PLAYER_PAGES.get(page);
        for (int index = 0; index < current.entries.size() && index < ENTRY_SLOTS.length; index++) {
            Entry entry = current.entries.get(index);
            container.setItem(ENTRY_SLOTS[index], card(entry));
        }

        container.setItem(4, named(
                Items.KNOWLEDGE_BOOK,
                adminPage ? "管理员命令" : current.title,
                adminPage ? "仅服务器 OP 可用" : "第 " + (page + 1) + "/" + PLAYER_PAGES.size() + " 页",
                "命令在前，作用在后"
        ));

        if (!adminPage && page > 0) {
            container.setItem(45, named(Items.ARROW, "上一页", "返回上一页"));
        }
        if (!adminPage && page + 1 < PLAYER_PAGES.size()) {
            container.setItem(47, named(Items.SPECTRAL_ARROW, "下一页", "查看后续命令"));
        }
        if (!adminPage
                && player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            container.setItem(49, named(Items.COMMAND_BLOCK, "管理员命令", "查看 OP 专用命令"));
        }
        if (adminPage) {
            container.setItem(49, named(Items.ARROW, "返回玩家指南", "退出管理员命令页"));
        }
        container.setItem(51, named(Items.CLOCK, "团队阶段", "查看阶段条件与当前进度"));
        container.setItem(53, named(Items.BARRIER, "关闭", "退出指南"));
        container.setChanged();
        broadcastChanges();
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput input, Player clickedPlayer) {
        if (!(clickedPlayer instanceof ServerPlayer serverPlayer)) {
            return;
        }
        Page current = adminPage ? ADMIN_PAGE : PLAYER_PAGES.get(page);
        int entryIndex = entryIndex(slotId);
        if (entryIndex >= 0 && entryIndex < current.entries.size()) {
            Entry entry = current.entries.get(entryIndex);
            if (handleEntryAction(serverPlayer, entry)) {
                return;
            }
            serverPlayer.closeContainer();
            serverPlayer.sendSystemMessage(Component.literal("点击填入：" + entry.command)
                    .withStyle(style -> style
                            .withColor(ChatFormatting.AQUA)
                            .withClickEvent(new ClickEvent.SuggestCommand(entry.command))));
            return;
        }
        if (!adminPage && slotId == 45 && page > 0) {
            serverPlayer.closeContainer();
            TownMarketMod.runNextTick(serverPlayer, () -> open(serverPlayer, page - 1));
        } else if (!adminPage && slotId == 47 && page + 1 < PLAYER_PAGES.size()) {
            serverPlayer.closeContainer();
            TownMarketMod.runNextTick(serverPlayer, () -> open(serverPlayer, page + 1));
        } else if (slotId == 49) {
            serverPlayer.closeContainer();
            if (adminPage) {
                TownMarketMod.runNextTick(serverPlayer, () -> open(serverPlayer, 0));
            } else {
                TownMarketMod.runNextTick(serverPlayer, () -> openAdmin(serverPlayer));
            }
        } else if (slotId == 51) {
            serverPlayer.closeContainer();
            TownMarketMod.runNextTick(serverPlayer, () -> StageMenu.open(serverPlayer));
        } else if (slotId == 53) {
            serverPlayer.closeContainer();
        }
    }

    private static boolean handleEntryAction(ServerPlayer player, Entry entry) {
        String command = entry.command;
        if (command.equals("/910 townmarket")) {
            player.closeContainer();
            TownMarketMod.runNextTick(player, () -> TownMarketMod.openTerminal(player));
            return true;
        }
        if (command.equals("/910 guide")) {
            player.closeContainer();
            TownMarketMod.runNextTick(player, () -> TownMarketMod.sendGuide(player));
            return true;
        }
        if (command.equals("/910 team")) {
            player.closeContainer();
            TownMarketMod.runNextTick(player, () -> openTeam(player));
            return true;
        }
        if (command.equals("/910 team create <名称>")) {
            player.closeContainer();
            TownMarketMod.runNextTick(player, () -> openTeam(player));
            return true;
        }
        if (command.equals("/910 townmarket search <关键词>")) {
            player.closeContainer();
            TownMarketMod.runNextTick(
                    player,
                    () -> MarketMenu.openSearchPrompt(player)
            );
            return true;
        }
        if (command.equals("/910 townmarket sell all")) {
            player.closeContainer();
            TownMarketMod.runNextTick(
                    player,
                    () -> MarketMenu.open(player, "all", 1, true)
            );
            return true;
        }
        if (command.equals("/910 townmarket sell hand")) {
            player.closeContainer();
            TownMarketMod.runNextTick(
                    player,
                    () -> MarketMenu.open(player, "all", 1, true)
            );
            return true;
        }
        if (command.equals("/910 townmarket unlocks")) {
            player.closeContainer();
            TownMarketMod.runNextTick(player, () -> StageMenu.open(player));
            return true;
        }
        if (command.contains("<")
                || command.contains("resetprices")
                || command.contains("data reset")
                || command.contains(" config enable")
                || command.contains(" config disable")) {
            return false;
        }
        if (!command.startsWith("/")) {
            return false;
        }
        player.closeContainer();
        TownMarketMod.runNextTick(player, () -> {
            var server = player.level().getServer();
            if (server != null) {
                server.getCommands().performPrefixedCommand(
                        player.createCommandSourceStack(),
                        command.substring(1)
                );
            }
        });
        return true;
    }

    private static void openTeam(ServerPlayer player) {
        if (TownMarketMod.teamStore().hasTeam(player.getUUID())) {
            TeamManageMenu.open(player);
        } else {
            TeamSetupMenu.open(player);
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

    @Override
    public boolean stillValid(Player player) {
        return !player.isRemoved();
    }

    private static ItemStack card(Entry entry) {
        List<String> lore = new ArrayList<>();
        lore.add(entry.description);
        lore.add("左键直接执行");
        return named(
                entry.icon,
                playerActionLabel(entry.command),
                lore.toArray(String[]::new)
        );
    }

    private static String playerActionLabel(String command) {
        return switch (command) {
            case "/910 townmarket" -> "打开菜市场";
            case "/910 guide" -> "使用指南";
            case "/910 team" -> "团队中心";
            case "/910 team create <名称>" -> "创建共享团队";
            case "/910 townmarket search <关键词>" -> "搜索商品";
            case "/910 townmarket sell hand", "/910 townmarket sell all" -> "出售背包物品";
            case "/910 townmarket orders" -> "查看团队订单";
            case "/910 townmarket collect" -> "领取物品到背包";
            case "/910 townmarket unlocks" -> "物资任务指引";
            case "/910 townmarket ae status" -> "检查 AE 连接";
            case "/910 townmarket mailbox bind" -> "绑定公共邮箱";
            case "/910 townmarket mailbox deliver" -> "投递到公共邮箱";
            default -> command;
        };
    }

    private static ItemStack named(Item item, String name, String... lore) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name)
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        List<Component> lines = new ArrayList<>();
        for (String line : lore) {
            lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
        }
        stack.set(DataComponents.LORE, new ItemLore(lines));
        return stack;
    }

    private record Entry(String command, String description, Item icon) {
    }

    private record Page(String title, List<Entry> entries) {
    }

    private static int entryIndex(int slotId) {
        for (int index = 0; index < ENTRY_SLOTS.length; index++) {
            if (ENTRY_SLOTS[index] == slotId) {
                return index;
            }
        }
        return -1;
    }
}

