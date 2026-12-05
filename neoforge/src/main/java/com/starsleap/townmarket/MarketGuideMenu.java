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
            new Page(
                    "从零开始",
                    "阅读顺序：先建立团队，再制作指南和终端，最后学习购买、领取、出售与阶段推进。",
                    List.of(
                            new Entry("info:read-order", "每一章只需从上往下阅读；绿色按钮可直接进入对应界面", Items.WRITABLE_BOOK),
                            new Entry("action:team", "先创建团队或加入朋友已有的团队", Items.NAME_TAG),
                            new Entry("action:guide-recipe", "使用四枚金锭和一本书制作《910菜市场使用指南》", Items.BOOK),
                            new Entry("action:terminal-plan", "准备钻石、末影珍珠、紫水晶、绿宝石、铁锭和金锭", Items.CRAFTING_TABLE),
                            new Entry("action:terminal-craft", "按下一章的三个模块依次制作终端", Items.EMERALD),
                            new Entry("action:market", "持有实体终端后打开市场；没有终端时不会显示市场界面", Items.EMERALD),
                            new Entry("info:first-goal", "第一目标：先建立团队并取得指南，再选择制作终端或寻找黑市", Items.NAME_TAG)
                    )
            ),
            new Page(
                    "黑市掮客路线",
                    "如果暂时不想收集完整终端材料，可以寻找村庄中的 910 黑市小摊，通过物品估价换取终端。",
                    List.of(
                            new Entry("info:vendor-find", "在村庄附近寻找红白雨棚、深色木柱和灯笼组成的小摊", Items.LANTERN),
                            new Entry("info:vendor-npc", "右键摊位中的掮客“阿玖”，打开黑市估价界面", ModItems.MARKET_CRATE.get()),
                            new Entry("info:vendor-shop", "上方货架出售第一阶段基础物资，使用团队余额按市场价购买", Items.EMERALD),
                            new Entry("info:vendor-price", "界面中的每件物品都按当前团队市场卖出价实时估价", Items.EMERALD),
                            new Entry("info:vendor-confirm", "点击物品、调整数量并再次确认后，物品才会交给掮客", Items.GOLD_INGOT),
                            new Entry("info:vendor-reward", "累计贡献达到 100 后，掮客赠送并授权一个市场终端", Items.ENDER_EYE),
                            new Entry("info:vendor-once", "奖励在每个世界存档中每人只发放一次；终端丢失后不会再次补发", Items.BARRIER)
                    )
            ),
            new Page(
                    "材料准备",
                    "不要一开始收集全部材料。先制作指南，再按终端主板、能源模块和结构框架逐项准备。",
                    List.of(
                            new Entry("info:guide-materials", "指南：一本书 + 四枚金锭，书本居中，四向金锭", Items.GOLD_INGOT),
                            new Entry("info:core-materials", "终端主板：书、钻石、末影珍珠、紫水晶碎片 2", Items.DIAMOND),
                            new Entry("info:energy-materials", "翡翠能源模块：绿宝石 4 + 金锭 1；共做 2 个", Items.EMERALD),
                            new Entry("info:frame-materials", "精铁结构框架：铁锭 4 + 金锭 1；共做 2 个", Items.IRON_INGOT),
                            new Entry("info:total-materials", "整条路线合计：绿宝石 8、铁锭 8、金锭 6、钻石 1、珍珠 1、紫水晶 2、书 2", Items.CHEST),
                            new Entry("info:recipe-book", "打开 JEI 或配方书，全部配方统一位于“910_market”配方组", Items.KNOWLEDGE_BOOK),
                            new Entry("info:gather-tip", "分批收集即可；缺料时先制作指南和主板，不必一次准备全部物品", Items.CHEST)
                    )
            ),
            new Page(
                    "制作终端",
                    "终端分为主板、能源模块、结构框架和最终组装四步。所有配方都是固定工作台图案。",
                    List.of(
                            new Entry("info:core-shape", "终端主板：末影珍珠在上，钻石居中，紫水晶在左右，书本在下", Items.ENDER_EYE),
                            new Entry("info:energy-shape", "能源模块：绿宝石在上下左右，金锭居中", Items.EMERALD),
                            new Entry("info:frame-shape", "结构框架：铁锭在上下左右，金锭居中", Items.IRON_INGOT),
                            new Entry("info:terminal-shape", "最终组装：主板居中，能源模块在上下，结构框架在左右", Items.CRAFTING_TABLE),
                            new Entry(
                                    "info:terminal-check",
                                    "完成后确认背包中有真实的“910菜市场终端”物品",
                                    ModItems.MARKET_TERMINAL.get()
                            ),
                            new Entry("action:market", "右键终端或按 I 打开市场", Items.EMERALD),
                            new Entry("info:terminal-ready", "组装成功后不要丢弃终端；它是当前服务器的实体访问凭证", Items.BARRIER)
                    )
            ),
            new Page(
                    "团队与权限",
                    "910菜市场不是个人商店。团队成员共享钱包、余额、订单和阶段，所有操作都由服务器记录。",
                    List.of(
                            new Entry("action:team", "打开团队中心，创建团队或查看当前团队", Items.NAME_TAG),
                            new Entry("info:roles", "创始人拥有全部权限；管理员可邀请和管理成员；普通成员可参与共享交易", Items.SHIELD),
                            new Entry("info:shared-wallet", "购买和出售使用团队共享余额，不提供个人余额和玩家转账", Items.GOLD_INGOT),
                            new Entry("info:world-data", "团队和授权只属于当前世界存档，不会跟随物品跨存档继承", Items.MAP),
                            new Entry("info:terminal-auth", "实体终端、当前世界授权和团队成员身份必须同时满足", Items.ENDER_EYE),
                            new Entry("action:guide", "返回指南首页时可继续下一篇", Items.WRITABLE_BOOK),
                            new Entry("info:team-permissions", "普通成员可以交易；改名、邀请和发放终端等操作由创始人或管理员执行", Items.SHIELD)
                    )
            ),
            new Page(
                    "认识市场界面",
                    "市场页面分为搜索、分类、商品卡、信息栏和底部操作区。第一次进入先认识区域，不要急着购买。",
                    List.of(
                            new Entry("action:search", "顶部搜索栏支持名称、物品 ID、拼音和首字母", Items.COMPASS),
                            new Entry("info:categories", "左侧是基础建材、矿物原料、家具装饰、鱼类和食物分类", Items.CHEST),
                            new Entry("info:cards", "中间卡片显示商品、分类、阶段、买入价、卖出价和今日剩余额度", Items.ITEM_FRAME),
                            new Entry("info:right-panel", "右侧显示团队余额、当前阶段、筛选、订单和领取入口", Items.NAME_TAG),
                            new Entry("info:bottom", "底部提供搜索、出售、指南、翻页和关闭按钮", Items.ARROW),
                            new Entry("action:stage", "打开物资任务指引，查看当前推荐目标", Items.CLOCK),
                            new Entry("info:return-view", "从阶段、指南或团队页面返回时，会恢复之前的分类、页码和搜索词", Items.COMPASS)
                    )
            ),
            new Page(
                    "购买商品",
                    "购买采用两步确认。第一次点击商品只打开确认页，真正扣款发生在确认按钮之后。",
                    List.of(
                            new Entry("action:market", "打开市场并选择一个当前阶段可购买的商品", Items.EMERALD),
                            new Entry("info:quantity", "确认页默认数量为 1，可调整为 1、8、满组或自定义档位", Items.GOLD_NUGGET),
                            new Entry("info:price", "确认页显示单价、预计金额、今日额度和交付去向", Items.GOLD_INGOT),
                            new Entry("info:confirm", "确认后服务器重新检查余额、额度、阶段和价格，再生成购买结果", Items.EMERALD_BLOCK),
                            new Entry("info:ae-delivery", "连接 AE 时直接进入 AE 网络；否则进入团队待领取列表", Items.ENDER_EYE),
                            new Entry("action:orders", "购买后打开订单页检查交付状态", Items.PAPER),
                            new Entry("info:buy-destination", "没有 AE 时物品先在待领取列表，领取后才进入背包", Items.CHEST)
                    )
            ),
            new Page(
                    "领取与公共邮箱",
                    "没有连接 AE 时，购买物品先进入团队待领取列表。领取到背包与投递邮箱是两种不同操作。",
                    List.of(
                            new Entry("action:orders", "查看当前所有待领取订单", Items.PAPER),
                            new Entry("action:collect", "把待领取订单直接放入玩家背包；背包满时会掉落在脚边", Items.CHEST),
                            new Entry("action:mailbox-bind", "看向箱子或木桶，将团队公共邮箱绑定到该容器", Items.BARREL),
                            new Entry("action:mailbox-deliver", "把订单投递到已绑定的公共邮箱", Items.HOPPER),
                            new Entry("info:mailbox-power", "自动投递要求邮箱所在区块已加载并收到红石信号", Items.REDSTONE),
                            new Entry("action:ae-status", "安装 AE2 时检查无线终端、网络连接和供电", Items.ENDER_EYE),
                            new Entry("info:empty-orders", "订单列表为空时，先检查物品是否已投递到邮箱或领取到背包", Items.BARREL)
                    )
            ),
            new Page(
                    "出售物资",
                    "出售页面直接读取背包。左键选择物品，只会打开数量确认，不会立刻扣除物品。",
                    List.of(
                            new Entry("action:sell", "打开出售页面，浏览背包中允许回收的基础物资", Items.GOLDEN_CARROT),
                            new Entry("info:sell-quantity", "选择物品后调整数量；默认 1 个，可加减或选择整组", Items.HOPPER),
                            new Entry("info:sell-confirm", "确认后服务器重新检查物品、价格、渠道和每日额度", Items.EMERALD_BLOCK),
                            new Entry("action:sell-all", "打开“卖全部背包”确认页；不可售物品和超额部分自动跳过", Items.CHEST),
                            new Entry("info:sell-quota", "基础物资 64、家具建材 96、末地 12、龙后 4；每个游戏日重置", Items.CLOCK),
                            new Entry("action:ae-status", "AE 已连接时可通过 AE 网络批量检查可售物资", Items.ENDER_EYE),
                            new Entry("info:sell-safety", "出售默认只选 1 个；只有再次确认后才会从背包扣除", Items.BARRIER)
                    )
            ),
            new Page(
                    "阶段与商品解锁",
                    "阶段严格按顺序推进。每次只开放一个阶段，不会因为条件同时满足而一次解锁全部内容。",
                    List.of(
                            new Entry("action:stage", "打开任务指引，从第一章开始查看当前目标", Items.CLOCK),
                            new Entry("info:basic-stage", "基础阶段：木材、石料、煤炭、少量粗矿、基础食物和通用材料", Items.CRAFTING_TABLE),
                            new Entry("info:production-stages", "随后依次开放矿业、农庄、渔业和牧场基础物资", Items.WHEAT),
                            new Entry("info:exploration-stage", "探索阶段开放通用制作物资；家具和装饰始终可以直接交易", Items.COMPASS),
                            new Entry("info:late-stages", "下界、末地和龙后阶段分别开放烈焰材料、末影材料与终局材料", Items.ENDER_EYE),
                            new Entry("info:no-equipment", "工具、武器、护甲、机器和高级功能设备永远不会进入市场", Items.BARRIER),
                            new Entry("info:stage-observe", "任务页只展示进度；自动解锁严格按顺序推进，一次只开放一个阶段", Items.CLOCK)
                    )
            ),
            new Page(
                    "价格、限量与常见问题",
                    "价格由团队成交和分类趋势推动，但始终有上下限。所有买卖都会检查团队每日额度。",
                    List.of(
                            new Entry("info:price-model", "价格 = 基准价 × 分类趋势 × 商品倍率 × 买卖系数", Items.GOLD_INGOT),
                            new Entry("info:price-bounds", "商品倍率 0.60～1.80，分类指数 0.70～1.45，单日最大变化 5%", Items.GOLD_BLOCK),
                            new Entry("info:lost-terminal", "终端丢失不会在重登时补发；需要重新制作或由团队管理员发放", Items.BARRIER),
                            new Entry("info:cross-server", "终端物品可以出现在背包，但只有当前服务器世界授权后才能打开", Items.ENDER_EYE),
                            new Entry("info:no-command-bypass", "快捷键、命令和右键都不能绕过实体终端与服务器权限检查", Items.COMMAND_BLOCK),
                            new Entry("action:guide", "遇到操作问题，从对应章节按顺序重新阅读", Items.KNOWLEDGE_BOOK),
                            new Entry("info:daily-reset", "价格与每日额度按游戏日更新，价格始终受上下限和单日涨跌幅约束", Items.CLOCK)
                    )
            )
    );

    private static final Page ADMIN_PAGE = new Page(
            "管理员命令",
            "本页仅对服务器管理员开放。普通玩家请返回线性指南。",
            List.of(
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
            )
    );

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
                adminPage
                        ? "仅服务器 OP 可用"
                        : "第 " + (page + 1) + "/" + PLAYER_PAGES.size() + " 章",
                adminPage ? "管理员功能页" : "线性游玩手册"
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
        if (command.startsWith("info:")) {
            return true;
        }
        if (command.equals("action:market") || command.equals("/910 townmarket")) {
            player.closeContainer();
            TownMarketMod.runNextTick(player, () -> TownMarketMod.openTerminal(player));
            return true;
        }
        if (command.equals("action:guide") || command.equals("/910 guide")) {
            player.closeContainer();
            TownMarketMod.runNextTick(player, () -> TownMarketMod.sendGuide(player));
            return true;
        }
        if (command.equals("action:team") || command.equals("/910 team")
                || command.equals("/910 team create <名称>")) {
            player.closeContainer();
            TownMarketMod.runNextTick(player, () -> openTeam(player));
            return true;
        }
        if (command.equals("action:search")
                || command.equals("/910 townmarket search <关键词>")) {
            player.closeContainer();
            TownMarketMod.runNextTick(
                    player,
                    () -> MarketMenu.openSearchPrompt(player)
            );
            return true;
        }
        if (command.equals("action:sell-all")
                || command.equals("/910 townmarket sell all")) {
            player.closeContainer();
            TownMarketMod.runNextTick(
                    player,
                    () -> MarketMenu.open(player, "all", 1, true)
            );
            return true;
        }
        if (command.equals("action:sell")
                || command.equals("/910 townmarket sell hand")) {
            player.closeContainer();
            TownMarketMod.runNextTick(
                    player,
                    () -> MarketMenu.open(player, "all", 1, true)
            );
            return true;
        }
        if (command.equals("action:stage")
                || command.equals("/910 townmarket unlocks")) {
            player.closeContainer();
            TownMarketMod.runNextTick(player, () -> StageMenu.open(player));
            return true;
        }
        if (command.startsWith("action:")) {
            String actual = switch (command) {
                case "action:orders" -> "910 townmarket view-orders";
                case "action:collect" -> "910 townmarket collect";
                case "action:ae-status" -> "910 townmarket ae status";
                case "action:mailbox-bind" -> "910 townmarket mailbox bind";
                case "action:mailbox-deliver" -> "910 townmarket mailbox deliver";
                case "action:guide-recipe", "action:terminal-plan",
                        "action:terminal-craft" -> "";
                default -> "";
            };
            if (actual.isBlank()) {
                return true;
            }
            player.closeContainer();
            TownMarketMod.runNextTick(player, () -> {
                var server = player.level().getServer();
                if (server != null) {
                    server.getCommands().performPrefixedCommand(
                            player.createCommandSourceStack(),
                            actual
                    );
                }
            });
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
        lore.add(entry.command.startsWith("info:")
                ? "阅读说明 · 使用下一页继续"
                : "左键直接执行");
        return named(
                entry.icon,
                playerActionLabel(entry.command),
                lore.toArray(String[]::new)
        );
    }

    private static String playerActionLabel(String command) {
        return switch (command) {
            case "info:read-order" -> "阅读顺序";
            case "info:first-goal" -> "第一个目标";
            case "info:vendor-find" -> "寻找黑市小摊";
            case "info:vendor-npc" -> "与掮客交互";
            case "info:vendor-shop" -> "购买前期物资";
            case "info:vendor-price" -> "实时市场估价";
            case "info:vendor-confirm" -> "确认交付物资";
            case "info:vendor-reward" -> "100点终端奖励";
            case "info:vendor-once" -> "奖励只发放一次";
            case "info:guide-materials" -> "指南材料";
            case "info:core-materials" -> "终端主板材料";
            case "info:energy-materials" -> "能源模块材料";
            case "info:frame-materials" -> "结构框架材料";
            case "info:total-materials" -> "完整材料清单";
            case "info:recipe-book" -> "配方书位置";
            case "info:gather-tip" -> "材料收集提示";
            case "info:core-shape" -> "主板摆放图案";
            case "info:energy-shape" -> "能源模块图案";
            case "info:frame-shape" -> "结构框架图案";
            case "info:terminal-shape" -> "终端组装图案";
            case "info:terminal-check" -> "成品检查";
            case "info:terminal-ready" -> "终端保管";
            case "info:roles" -> "团队身份";
            case "info:shared-wallet" -> "共享钱包";
            case "info:world-data" -> "存档隔离";
            case "info:terminal-auth" -> "终端授权";
            case "info:team-permissions" -> "成员可用操作";
            case "info:categories" -> "商品分类";
            case "info:cards" -> "商品卡片";
            case "info:right-panel" -> "右侧信息栏";
            case "info:bottom" -> "底部操作区";
            case "info:return-view" -> "返回位置";
            case "info:quantity" -> "购买数量";
            case "info:price" -> "价格与额度";
            case "info:confirm" -> "服务端确认";
            case "info:ae-delivery" -> "AE 交付";
            case "info:buy-destination" -> "购买物品去向";
            case "info:mailbox-power" -> "邮箱红石信号";
            case "info:empty-orders" -> "订单为空";
            case "info:sell-quantity" -> "出售数量";
            case "info:sell-confirm" -> "出售确认";
            case "info:sell-quota" -> "每日出售额度";
            case "info:sell-safety" -> "出售安全确认";
            case "info:basic-stage" -> "基础阶段";
            case "info:production-stages" -> "生产阶段";
            case "info:exploration-stage" -> "探索阶段";
            case "info:late-stages" -> "后期阶段";
            case "info:no-equipment" -> "禁止交易物品";
            case "info:stage-observe" -> "阶段推进方式";
            case "info:price-model" -> "价格公式";
            case "info:price-bounds" -> "价格边界";
            case "info:lost-terminal" -> "终端丢失";
            case "info:cross-server" -> "跨服终端";
            case "info:no-command-bypass" -> "不可绕过";
            case "info:daily-reset" -> "每日刷新";
            case "action:team" -> "打开团队中心";
            case "action:guide" -> "重新阅读指南";
            case "action:market" -> "打开菜市场";
            case "action:search" -> "搜索商品";
            case "action:sell" -> "出售背包物品";
            case "action:sell-all" -> "卖全部背包";
            case "action:orders" -> "查看团队订单";
            case "action:collect" -> "领取到背包";
            case "action:stage" -> "打开任务指引";
            case "action:ae-status" -> "检查 AE 连接";
            case "action:mailbox-bind" -> "绑定公共邮箱";
            case "action:mailbox-deliver" -> "投递到公共邮箱";
            case "action:guide-recipe" -> "制作使用指南";
            case "action:terminal-plan" -> "准备终端材料";
            case "action:terminal-craft" -> "开始制作终端";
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

    private record Page(String title, String summary, List<Entry> entries) {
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

