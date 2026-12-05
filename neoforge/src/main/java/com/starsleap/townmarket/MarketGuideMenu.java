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
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;

public final class MarketGuideMenu extends TownMarketMenu {
    private enum AdminView {
        OVERVIEW,
        PLAYERS,
        PLAYER_ACTIONS,
        PLAYER_GLOBAL,
        PLAYER_CHANNELS,
        PLAYER_CHANNEL_ACTIONS,
        CHANNELS,
        CHANNEL_ACTIONS,
        TEAMS,
        TEAM_ACTIONS,
        TEAM_MEMBERS,
        TEAM_MEMBER_ACTIONS,
        TEAM_CHANNELS,
        TEAM_CHANNEL_ACTIONS,
        TEAM_DISBAND,
        TEAM_AMOUNT,
        OUTPOSTS,
        OUTPOST_LIST,
        OUTPOST_ACTIONS,
        MAINTENANCE,
        CONFIG_PACKS,
        CONFIG_PACK_ACTIONS,
        DANGER
    }

    private static final int[] ENTRY_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
    };
    private static final int ADMIN_LIST_LIMIT = 10;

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
                            new Entry("info:vendor-find", "隐蔽的 910 前哨不会直接标记；需要探索村庄并寻找红白雨棚与 910 旗帜", Items.LANTERN),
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
                            new Entry("info:team-permissions", "团队最多 6 人；持有指南或市场权限的成员可邀请并给队友授权；离队后授权和黑市贡献会重置", Items.SHIELD)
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

    private final ServerPlayer player;
    private final SimpleContainer container;
    private int page;
    private boolean adminPage;
    private AdminView adminView;
    private String adminTarget;

    private MarketGuideMenu(
            int id,
            Inventory inventory,
            SimpleContainer container,
            ServerPlayer player,
            int page,
            AdminView adminView,
            String adminTarget
    ) {
        super(id, inventory, container);
        this.player = player;
        this.container = container;
        this.adminView = adminView;
        this.adminPage = adminView != null;
        this.adminTarget = adminTarget == null ? "" : adminTarget;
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
                        null,
                        ""
                ),
                Component.literal(
                        "910菜市场使用指南|rows=" + PLAYER_PAGES.get(
                                Math.max(0, Math.min(page, PLAYER_PAGES.size() - 1))
                        ).entries.size()
                )
        ));
    }

    static void openAdmin(ServerPlayer player) {
        openAdmin(player, AdminView.OVERVIEW, "");
    }

    private static void openAdmin(ServerPlayer player, AdminView view, String target) {
        if (!canManage(player)) {
            player.sendSystemMessage(Component.literal("只有服务器管理员可以打开管理操作中心。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        SimpleContainer container = new SimpleContainer(54);
        AdminView safeView = view == null ? AdminView.OVERVIEW : view;
        String normalizedTarget = target == null ? "" : target;
        String title = safeView == AdminView.TEAM_AMOUNT
                ? "910管理员 · 团队余额输入|"
                        + normalizedTarget
                : "910菜市场使用指南 · " + adminTitle(safeView);
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new MarketGuideMenu(
                        id,
                        inventory,
                        container,
                        player,
                        0,
                        safeView,
                        normalizedTarget
                ),
                Component.literal(title)
        ));
    }

    private void rebuild() {
        for (int slot = 0; slot < 54; slot++) {
            container.setItem(slot, ItemStack.EMPTY);
        }

        Page current = adminPage ? null : PLAYER_PAGES.get(page);
        List<Entry> entries = adminPage ? adminEntries() : current.entries;
        for (int index = 0; index < entries.size() && index < ENTRY_SLOTS.length; index++) {
            Entry entry = entries.get(index);
            container.setItem(ENTRY_SLOTS[index], card(entry));
        }

        container.setItem(4, named(
                Items.KNOWLEDGE_BOOK,
                adminPage ? adminTitle(adminView) : current.title,
                adminPage
                        ? "按钮式管理操作 · 仅服务器管理员可用"
                        : "第 " + (page + 1) + "/" + PLAYER_PAGES.size() + " 章",
                adminPage ? "逐项选择，无需输入命令" : "线性游玩手册"
        ));

        if (!adminPage && page > 0) {
            container.setItem(45, named(Items.ARROW, "上一页", "返回上一页"));
        }
        if (!adminPage && page + 1 < PLAYER_PAGES.size()) {
            container.setItem(47, named(Items.SPECTRAL_ARROW, "下一页", "查看后续内容"));
        }
        if (!adminPage
                && canManage(player)) {
            container.setItem(49, named(Items.COMMAND_BLOCK, "管理员中心", "打开按钮式管理操作"));
        }
        if (adminPage) {
            if (adminView != AdminView.OVERVIEW) {
                container.setItem(45, named(Items.ARROW, "返回上级", "回到上一级管理菜单"));
            }
            container.setItem(49, named(Items.WRITABLE_BOOK, "玩家指南", "返回普通玩家线性指南"));
        }
        container.setItem(51, named(Items.CLOCK, "团队阶段", "查看阶段条件与当前进度"));
        container.setItem(53, named(Items.BARRIER, "关闭", "退出指南"));
        container.setChanged();
        broadcastChanges();
    }

    private void switchPlayerPage(int nextPage) {
        adminPage = false;
        adminView = null;
        adminTarget = "";
        page = Math.max(0, Math.min(nextPage, PLAYER_PAGES.size() - 1));
        rebuild();
    }

    private void switchAdminView(AdminView nextView, String nextTarget) {
        if (!canManage(player)) {
            player.closeContainer();
            return;
        }
        adminPage = true;
        adminView = nextView == null ? AdminView.OVERVIEW : nextView;
        adminTarget = nextTarget == null ? "" : nextTarget;
        page = 0;
        rebuild();
    }

    private List<Entry> adminEntries() {
        return switch (adminView) {
            case OVERVIEW -> List.of(
                    adminEntry("admin:status", "市场状态",
                            "查看团队数、成员、商品、全服渠道和待送达订单。只读，不会修改数据。",
                            Items.COMPARATOR),
                    adminEntry("admin:players", "玩家与权限",
                            "从在线玩家列表中选择一名玩家，再授予访问权、撤销权限或发放终端。",
                            Items.PLAYER_HEAD),
                    adminEntry("admin:channels", "阶段与渠道",
                            "选择阶段渠道后，可以开放或暂停该渠道。每次操作都有独立确认页面。",
                            Items.EMERALD),
                    adminEntry("admin:teams", "团队余额",
                            "从服务器团队列表中选择团队，再用界面输入框设置或增加共享余额。",
                            Items.GOLD_BLOCK),
                    adminEntry("admin:outposts", "黑市前哨",
                            "在脚下生成 910 黑市结构，或为旧存档随机补种被 910 占领的村庄。",
                            ModBlocks.MARKET_BANNER.get().asItem()),
                    adminEntry("admin:maintenance", "价格与配置维护",
                            "重置行情、同步商品目录或重新载入阶段和经济配置。",
                            Items.REDSTONE),
                    adminEntry("admin:danger", "危险操作",
                            "清空当前世界的团队、余额、订单和终端授权。必须再次确认并需要管理员权限。",
                            Items.BARRIER)
            );
            case PLAYERS -> {
                List<ServerPlayer> online = onlinePlayers();
                if (online.isEmpty()) {
                    yield List.of(adminEntry(
                            "admin:noop",
                            "暂无在线玩家",
                            "当前没有可以选择的目标，返回上一级等待玩家上线。",
                            Items.BARRIER
                    ));
                }
                List<Entry> result = new ArrayList<>();
                result.add(adminEntry(
                        "admin:players-global",
                        "全体在线玩家",
                        "对服务器所有在线玩家执行终端、完整授权或管理员指南操作。",
                        Items.PLAYER_HEAD
                ));
                result.addAll(online.stream()
                        .limit(ADMIN_LIST_LIMIT - 1)
                        .map(target -> {
                            MarketState team = TownMarketMod.teamStore().teamFor(target.getUUID());
                            boolean authorized = TownMarketMod.teamStore()
                                    .isAuthorized(target.getUUID());
                            return adminEntry(
                                    "admin:player:" + target.getUUID(),
                                    target.getGameProfile().name(),
                                    "团队：" + team.name + " · 市场权限："
                                            + (authorized ? "已授权" : "未授权")
                                            + "。点击进入该玩家的操作菜单。",
                                    authorized ? Items.EMERALD : Items.PLAYER_HEAD
                            );
                        })
                        .toList());
                yield result;
            }
            case PLAYER_ACTIONS -> playerActionEntries();
            case PLAYER_GLOBAL -> List.of(
                    adminEntry(
                            "admin:players-global:bookall",
                            "给全体玩家发放终端",
                            "为所有在线玩家发放并授权 910 菜市场终端。",
                            ModItems.MARKET_TERMINAL.get()
                    ),
                    adminEntry(
                            "admin:players-global:grantall",
                            "全体完整授权",
                            "给所有在线玩家终端和指南，并解锁全服全部阶段。",
                            Items.NETHER_STAR
                    ),
                    adminEntry(
                            "admin:players-global:guide",
                            "向全体打开管理员指南",
                            "让所有在线玩家打开当前管理员操作中心。",
                            ModItems.GUIDE_BOOK.get()
                    )
            );
            case PLAYER_CHANNELS -> channelEntries("admin:player-channel:");
            case PLAYER_CHANNEL_ACTIONS -> playerChannelActionEntries();
            case CHANNELS -> {
                List<Entry> result = new ArrayList<>();
                result.add(adminEntry(
                        "admin:channel:all",
                        "全部阶段",
                        "一次处理所有渠道；开放后全部阶段可用，暂停后仅保留基础阶段。",
                        Items.NETHER_STAR
                ));
                for (String channel : TownMarketMod.allChannels()) {
                    if (channel.equals("basic")) {
                        continue;
                    }
                    boolean unlocked = TownMarketMod.teamStore()
                            .globalUnlockedChannels.contains(channel);
                    result.add(adminEntry(
                            "admin:channel:" + channel,
                            TownMarketMod.displayChannelName(channel),
                            (unlocked ? "当前状态：全服已开放。" : "当前状态：尚未开放。")
                                    + "点击后可选择开放或暂停。",
                            unlocked ? Items.EMERALD : Items.COAL
                    ));
                }
                yield result;
            }
            case CHANNEL_ACTIONS -> channelActionEntries();
            case TEAMS -> TownMarketMod.teamStore().sortedTeams().stream()
                    .limit(ADMIN_LIST_LIMIT)
                    .map(team -> adminEntry(
                            "admin:team:" + team.id,
                            team.name,
                            "成员：" + team.memberRoles.size()
                                    + " · 共享余额：" + TownMarketMod.formatMoney(team.balance)
                                    + "。点击进入余额操作。",
                            TeamStore.DEFAULT_TEAM_ID.equals(team.id)
                                    ? Items.GOLD_INGOT
                                    : Items.GOLD_BLOCK
                    ))
                    .toList();
            case TEAM_ACTIONS -> teamActionEntries();
            case TEAM_MEMBERS -> teamMemberEntries();
            case TEAM_MEMBER_ACTIONS -> teamMemberActionEntries();
            case TEAM_CHANNELS -> channelEntries("admin:team-channel:");
            case TEAM_CHANNEL_ACTIONS -> teamChannelActionEntries();
            case TEAM_DISBAND -> List.of(adminEntry(
                    "admin:team-disband:confirm",
                    "确认强制解散",
                    "把团队全部成员移回默认小镇，并删除该团队的余额、订单和阶段数据。",
                    Items.TNT
            ));
            case TEAM_AMOUNT -> List.of();
            case OUTPOSTS -> List.of(
                    adminEntry(
                            "admin:outposts:list",
                            "列出全部前哨",
                            "在聊天栏输出当前存档记录的全部黑市前哨、坐标和距离。",
                            Items.MAP
                    ),
                    adminEntry(
                            "admin:outposts:nearest",
                            "查询最近前哨",
                            "只显示当前维度最近已记录前哨的坐标和距离。",
                            Items.COMPASS
                    ),
                    adminEntry(
                            "admin:outposts:tp-nearest",
                            "传送到最近前哨",
                            "管理员专用；直接传送到距离最近的已记录前哨。",
                            Items.ENDER_PEARL
                    ),
                    adminEntry(
                            "admin:outposts:select",
                            "按编号传送",
                            "打开前哨列表，选择具体编号后确认传送。",
                            Items.COMPASS
                    ),
                    adminEntry(
                            "admin:outposts:locate-structure",
                            "定位未探索摊位",
                            "显示最近结构的方向和地表 X/Z 坐标；Y 坐标会在传送时自动落到安全地面。",
                            Items.SPYGLASS
                    ),
                    adminEntry(
                            "admin:outposts:tp-structure",
                            "传送到未探索摊位",
                            "先由服务器生成目标区域并确认安全落点，再执行传送；过程中终端会自动关闭。",
                            Items.ENDER_PEARL
                    ),
                    adminEntry(
                            "admin:outposts:refresh",
                            "强制刷新结构",
                            "只重载已生成结构的旗帜、库存和 NPC，不会新增建筑。",
                            Items.REDSTONE_LAMP
                    )
            );
            case OUTPOST_LIST -> outpostEntries();
            case OUTPOST_ACTIONS -> List.of(adminEntry(
                    "admin:outpost-teleport",
                    "传送到该前哨",
                    "传送至当前选择的前哨记录。编号：" + adminTarget,
                    Items.ENDER_PEARL
            ));
            case MAINTENANCE -> List.of(
                    adminEntry(
                            "admin:maintenance:configpacks",
                            "配置包管理",
                            "查看、启用、停用或重载 910 阶段与经济配置包。",
                            Items.BOOKSHELF
                    ),
                    adminEntry("admin:maintenance:prices", "重置商品行情",
                            "把所有团队的价格、买卖次数和供需状态恢复为基础值。不会删除团队余额。",
                            Items.REPEATER),
                    adminEntry("admin:maintenance:catalog", "同步商品目录",
                            "扫描当前整合包，把新安装模组中的基础物资同步到商品目录。",
                            Items.BOOKSHELF),
                    adminEntry("admin:maintenance:reload", "重载配置",
                            "重新读取阶段、经济和商品白名单配置，随后自动检查阶段解锁。",
                            Items.REDSTONE_LAMP),
                    adminEntry("admin:maintenance:rules", "只重载阶段规则",
                            "重新读取所有 910 阶段渠道配置，并重新评估团队解锁。",
                            Items.REPEATER),
                    adminEntry("admin:maintenance:configpath", "查看配置目录",
                            "在聊天栏显示当前世界使用的 910 配置目录路径。",
                            Items.NAME_TAG)
            );
            case CONFIG_PACKS -> configPackEntries();
            case CONFIG_PACK_ACTIONS -> configPackActionEntries();
            case DANGER -> List.of(
                    adminEntry("admin:danger:reset", "确认清空当前世界数据",
                            "会备份原数据，然后清空全部团队、余额、订单和终端授权。此操作影响所有玩家。",
                            Items.TNT)
            );
        };
    }

    private List<Entry> playerActionEntries() {
        ServerPlayer target = onlinePlayer(adminTarget);
        if (target == null) {
            return List.of(adminEntry(
                    "admin:noop",
                    "玩家已离线",
                    "返回玩家列表重新选择。",
                    Items.BARRIER
            ));
        }
        boolean authorized = TownMarketMod.teamStore().isAuthorized(target.getUUID());
        return List.of(
                adminEntry(
                        "admin:player:" + target.getUUID() + ":grant",
                        authorized ? "刷新访问权限" : "授予访问权限",
                        authorized
                                ? "重新确认该玩家在当前存档中的市场访问权，并补发缺失的终端。"
                                : "授予当前存档的市场访问权，并发放一个 910 菜市场终端。",
                        Items.EMERALD_BLOCK
                ),
                adminEntry(
                        "admin:player:" + target.getUUID() + ":revoke",
                        "撤销访问权限",
                        "立即撤销该玩家在当前存档的访问权。已有终端不会因此消失，但无法打开市场。",
                        Items.BARRIER
                ),
                adminEntry(
                        "admin:player:" + target.getUUID() + ":terminal",
                        "发放终端",
                        "向该玩家发放一个新的 910 菜市场终端，不改变其他团队或阶段数据。",
                        ModItems.MARKET_TERMINAL.get()
                ),
                adminEntry(
                        "admin:player:" + target.getUUID() + ":guide",
                        "打开管理员指南",
                        "让该玩家直接打开按钮式管理员操作中心，便于现场处理问题。",
                        ModItems.GUIDE_BOOK.get()
                ),
                adminEntry(
                        "admin:player:" + target.getUUID() + ":grantall",
                        "完整授权",
                        "发放终端和指南，并解锁全服全部阶段渠道。",
                        Items.NETHER_STAR
                ),
                adminEntry(
                        "admin:player:" + target.getUUID() + ":channels",
                        "单独开放渠道",
                        "选择某个阶段渠道，仅向该玩家授予对应访问渠道。",
                        Items.EMERALD
                )
        );
    }

    private List<Entry> channelActionEntries() {
        String channel = adminTarget;
        if (channel.isBlank()) {
            return List.of();
        }
        return List.of(
                adminEntry(
                        "admin:channel:" + channel + ":unlock",
                        "开放渠道",
                        "向所有团队开放“" + channelLabel(channel)
                                + "”，并取消该渠道的手动暂停状态。",
                        Items.EMERALD_BLOCK
                ),
                adminEntry(
                        "admin:channel:" + channel + ":relock",
                        "暂停渠道",
                        "从所有团队撤销“" + channelLabel(channel)
                                + "”，并把该渠道标记为管理员暂停。基础阶段不能暂停。",
                        Items.COAL_BLOCK
                )
        );
    }

    private List<Entry> teamActionEntries() {
        MarketState team = TownMarketMod.teamStore().teams.get(adminTarget);
        if (team == null) {
            return List.of(adminEntry(
                    "admin:noop",
                    "团队不存在",
                    "返回团队列表重新选择。",
                    Items.BARRIER
            ));
        }
        return List.of(
                adminEntry(
                        "admin:team:" + team.id + ":info",
                        "查看团队详情",
                        "查看团队 ID、成员、余额、订单和已解锁渠道。",
                        Items.WRITABLE_BOOK
                ),
                adminEntry(
                        "admin:team:" + team.id + ":amount:set",
                        "设置共享余额",
                        "打开金额输入框，把团队余额直接设为指定数值。当前余额："
                                + TownMarketMod.formatMoney(team.balance),
                        Items.GOLD_BLOCK
                ),
                adminEntry(
                        "admin:team:" + team.id + ":amount:add",
                        "增加共享余额",
                        "打开金额输入框，在现有余额上增加指定数值。允许输入负数用于扣减。",
                        Items.GOLD_INGOT
                ),
                adminEntry(
                        "admin:team:" + team.id + ":members",
                        "成员与角色",
                        "选择在线玩家，加入团队、移回默认小镇或调整成员身份。",
                        Items.PLAYER_HEAD
                ),
                adminEntry(
                        "admin:team:" + team.id + ":book",
                        "给全队发放终端",
                        "向该团队全部在线成员发放并授权 910 菜市场终端。",
                        ModItems.MARKET_TERMINAL.get()
                ),
                adminEntry(
                        "admin:team:" + team.id + ":channels",
                        "团队阶段渠道",
                        "单独开放或暂停该团队的某个阶段渠道。",
                        Items.EMERALD
                ),
                adminEntry(
                        "admin:team:" + team.id + ":resetprices",
                        "重置团队行情",
                        "只重置该团队的市场价格、分类指数和当日成交统计。",
                        Items.REPEATER
                ),
                adminEntry(
                        "admin:team:" + team.id + ":disband",
                        "强制解散团队",
                        "把成员移回默认小镇并删除团队数据；需要在确认页面再次操作。",
                        Items.TNT
                )
        );
    }

    private List<Entry> channelEntries(String commandPrefix) {
        List<Entry> result = new ArrayList<>();
        result.add(adminEntry(
                commandPrefix + adminTarget + ":all",
                "全部阶段",
                "一次性处理全部阶段渠道。",
                Items.NETHER_STAR
        ));
        for (String channel : TownMarketMod.allChannels()) {
            if (channel.equals("basic")) {
                continue;
            }
            result.add(adminEntry(
                    commandPrefix + adminTarget + ":" + channel,
                    TownMarketMod.displayChannelName(channel),
                    "选择后查看该渠道的开放或暂停操作。",
                    Items.EMERALD
            ));
        }
        return result;
    }

    private List<Entry> playerChannelActionEntries() {
        String[] parts = adminTarget.split("\\|", 2);
        if (parts.length != 2 || onlinePlayer(parts[0]) == null) {
            return List.of();
        }
        return List.of(
                adminEntry(
                        "admin:player-channel-grant",
                        "授予该渠道",
                        "向该玩家发放终端和指南，并开放“" + channelLabel(parts[1]) + "”。",
                        Items.EMERALD_BLOCK
                )
        );
    }

    private List<Entry> teamMemberEntries() {
        MarketState team = TownMarketMod.teamStore().teams.get(adminTarget);
        if (team == null) {
            return List.of();
        }
        return onlinePlayers().stream()
                .limit(ADMIN_LIST_LIMIT)
                .map(target -> adminEntry(
                        "admin:team-member:" + team.id + ":" + target.getUUID(),
                        target.getGameProfile().name(),
                        "当前身份：" + TownMarketMod.roleDisplayName(
                                team.roleOf(target.getUUID().toString())
                        ),
                        team.isMember(target.getUUID().toString())
                                ? Items.PLAYER_HEAD
                                : Items.NAME_TAG
                ))
                .toList();
    }

    private List<Entry> teamMemberActionEntries() {
        String[] parts = adminTarget.split("\\|", 2);
        if (parts.length != 2) {
            return List.of();
        }
        MarketState team = TownMarketMod.teamStore().teams.get(parts[0]);
        ServerPlayer target = onlinePlayer(parts[1]);
        if (team == null || target == null) {
            return List.of();
        }
        return List.of(
                adminEntry(
                        "admin:team-member-add",
                        "加入 / 移入团队",
                        "把该玩家加入所选团队；若已有普通成员身份，会先离开原团队。",
                        Items.EMERALD
                ),
                adminEntry(
                        "admin:team-member-remove",
                        "移回默认小镇",
                        "从该团队移除并放回默认小镇。创始人必须先转移身份。",
                        Items.BARRIER
                ),
                adminEntry(
                        "admin:team-member-promote",
                        "设为团队管理员",
                        "把该成员身份调整为管理员，可邀请和管理成员。",
                        Items.SHIELD
                ),
                adminEntry(
                        "admin:team-member-demote",
                        "降为普通成员",
                        "把该成员身份调整为普通成员。",
                        Items.NAME_TAG
                ),
                adminEntry(
                        "admin:team-member-founder",
                        "转移创始人",
                        "把创始人身份转移给该成员，原创始人降为管理员。",
                        Items.GOLDEN_HELMET
                )
        );
    }

    private List<Entry> teamChannelActionEntries() {
        String[] parts = adminTarget.split("\\|", 2);
        if (parts.length != 2 || !TownMarketMod.teamStore().teams.containsKey(parts[0])) {
            return List.of();
        }
        return List.of(
                adminEntry(
                        "admin:team-channel-unlock",
                        "开放渠道",
                        "为该团队开放“" + channelLabel(parts[1]) + "”。",
                        Items.EMERALD_BLOCK
                ),
                adminEntry(
                        "admin:team-channel-relock",
                        "暂停渠道",
                        "暂停该团队的“" + channelLabel(parts[1]) + "”。",
                        Items.COAL_BLOCK
                )
        );
    }

    private List<Entry> configPackEntries() {
        List<String> names = ConfigPacks.names(TownMarketMod.configDirectory());
        if (names.isEmpty()) {
            return List.of(adminEntry(
                    "admin:noop",
                    "没有配置包",
                    "当前配置目录中没有可管理的 JSON 配置包。",
                    Items.BARRIER
            ));
        }
        return names.stream()
                .limit(ADMIN_LIST_LIMIT)
                .map(name -> adminEntry(
                        "admin:config-pack:" + name,
                        name,
                        "选择后可以启用、停用或重载这个配置包。",
                        Items.BOOK
                ))
                .toList();
    }

    private List<Entry> configPackActionEntries() {
        if (adminTarget.isBlank()) {
            return List.of();
        }
        return List.of(
                adminEntry(
                        "admin:config-pack-enable",
                        "启用配置包",
                        "启用“" + adminTarget + "”并立即重载阶段规则。",
                        Items.DYE.lime()
                ),
                adminEntry(
                        "admin:config-pack-disable",
                        "停用配置包",
                        "停用“" + adminTarget + "”并立即重载阶段规则。",
                        Items.DYE.gray()
                )
        );
    }

    private List<Entry> outpostEntries() {
        List<VillageMarketCommands.StallSummary> stalls =
                VillageMarketCommands.summaries(player);
        if (stalls.isEmpty()) {
            return List.of(adminEntry(
                    "admin:noop",
                    "没有已记录前哨",
                    "先探索或使用旧存档补种功能。",
                    Items.BARRIER
            ));
        }
        return stalls.stream()
                .limit(ADMIN_LIST_LIMIT)
                .map(stall -> adminEntry(
                        "admin:outpost:" + stall.index(),
                        "前哨 " + stall.index(),
                        stall.dimension() + " · 地表坐标 "
                                + stall.pos().getX() + ", " + stall.pos().getZ()
                                + " · 距离 " + (int) stall.distance() + " 格",
                        Items.LANTERN
                ))
                .toList();
    }

    private static Entry adminEntry(String command, String label, String description, Item icon) {
        return new Entry(command, description, icon, label);
    }

    private List<ServerPlayer> onlinePlayers() {
        var server = player.level().getServer();
        if (server == null) {
            return List.of();
        }
        return server.getPlayerList().getPlayers().stream()
                .sorted((left, right) -> String.CASE_INSENSITIVE_ORDER.compare(
                        left.getGameProfile().name(),
                        right.getGameProfile().name()
                ))
                .toList();
    }

    private ServerPlayer onlinePlayer(String playerId) {
        var server = player.level().getServer();
        if (server == null) {
            return null;
        }
        for (ServerPlayer online : server.getPlayerList().getPlayers()) {
            if (online.getUUID().toString().equals(playerId)) {
                return online;
            }
        }
        return null;
    }

    private static String channelLabel(String channel) {
        return "all".equals(channel)
                ? "全部阶段"
                : TownMarketMod.displayChannelName(channel);
    }

    private static String adminTitle(AdminView view) {
        return switch (view) {
            case OVERVIEW -> "管理员操作中心";
            case PLAYERS -> "选择在线玩家";
            case PLAYER_ACTIONS -> "玩家权限操作";
            case CHANNELS -> "选择阶段渠道";
            case CHANNEL_ACTIONS -> "渠道开放与暂停";
            case TEAMS -> "选择团队";
            case TEAM_ACTIONS -> "团队余额操作";
            case TEAM_AMOUNT -> "输入团队余额";
            case OUTPOSTS -> "黑市前哨与旧存档补种";
            case MAINTENANCE -> "价格与配置维护";
            case PLAYER_GLOBAL -> "全体在线玩家操作";
            case PLAYER_CHANNELS -> "选择要授予玩家的渠道";
            case PLAYER_CHANNEL_ACTIONS -> "玩家渠道授权";
            case TEAM_MEMBERS -> "选择团队成员或玩家";
            case TEAM_MEMBER_ACTIONS -> "团队成员与角色";
            case TEAM_CHANNELS -> "选择团队渠道";
            case TEAM_CHANNEL_ACTIONS -> "团队渠道操作";
            case TEAM_DISBAND -> "确认强制解散团队";
            case OUTPOST_LIST -> "选择要传送的前哨";
            case OUTPOST_ACTIONS -> "前哨传送操作";
            case CONFIG_PACKS -> "选择 910 配置包";
            case CONFIG_PACK_ACTIONS -> "配置包操作";
            case DANGER -> "危险操作确认";
        };
    }

    private static AdminView adminParent(AdminView view) {
        return switch (view) {
            case PLAYERS, CHANNELS, TEAMS, OUTPOSTS, MAINTENANCE, DANGER ->
                    AdminView.OVERVIEW;
            case PLAYER_ACTIONS, PLAYER_GLOBAL -> AdminView.PLAYERS;
            case PLAYER_CHANNELS -> AdminView.PLAYER_ACTIONS;
            case PLAYER_CHANNEL_ACTIONS -> AdminView.PLAYER_CHANNELS;
            case CHANNEL_ACTIONS -> AdminView.CHANNELS;
            case TEAM_ACTIONS, TEAM_AMOUNT -> AdminView.TEAMS;
            case TEAM_MEMBERS, TEAM_CHANNELS, TEAM_DISBAND -> AdminView.TEAM_ACTIONS;
            case TEAM_MEMBER_ACTIONS -> AdminView.TEAM_MEMBERS;
            case TEAM_CHANNEL_ACTIONS -> AdminView.TEAM_CHANNELS;
            case OUTPOST_LIST, OUTPOST_ACTIONS -> AdminView.OUTPOSTS;
            case CONFIG_PACKS -> AdminView.MAINTENANCE;
            case CONFIG_PACK_ACTIONS -> AdminView.CONFIG_PACKS;
            case OVERVIEW -> AdminView.OVERVIEW;
        };
    }

    private static boolean canManage(ServerPlayer player) {
        return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    private static boolean canDestructivelyManage(ServerPlayer player) {
        return player.permissions().hasPermission(Permissions.COMMANDS_ADMIN);
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput input, Player clickedPlayer) {
        if (!(clickedPlayer instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (adminPage && !canManage(serverPlayer)) {
            serverPlayer.closeContainer();
            serverPlayer.sendSystemMessage(Component.literal("管理员权限已失效，操作中心已关闭。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        List<Entry> entries = adminPage ? adminEntries() : PLAYER_PAGES.get(page).entries;
        int entryIndex = entryIndex(slotId);
        if (entryIndex >= 0 && entryIndex < entries.size()) {
            Entry entry = entries.get(entryIndex);
            if (adminPage) {
                handleAdminEntry(serverPlayer, entry.command);
                return;
            }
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
        if (adminPage && slotId == 45 && adminView != AdminView.OVERVIEW) {
            switchAdminView(adminParent(adminView), "");
            return;
        }
        if (!adminPage && slotId == 45 && page > 0) {
            switchPlayerPage(page - 1);
        } else if (!adminPage && slotId == 47 && page + 1 < PLAYER_PAGES.size()) {
            switchPlayerPage(page + 1);
        } else if (slotId == 49) {
            if (adminPage) {
                switchPlayerPage(0);
            } else {
                switchAdminView(AdminView.OVERVIEW, "");
            }
        } else if (slotId == 51) {
            serverPlayer.closeContainer();
            TownMarketMod.runNextTick(serverPlayer, () -> StageMenu.open(serverPlayer));
        } else if (slotId == 53) {
            serverPlayer.closeContainer();
        }
    }

    private void handleAdminEntry(ServerPlayer actor, String command) {
        if (!canManage(actor)) {
            actor.closeContainer();
            actor.sendSystemMessage(Component.literal("管理员权限已失效，操作已取消。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        switch (command) {
            case "admin:status" -> executeAdminCommand(
                    actor,
                    "910 admin status",
                    AdminView.OVERVIEW,
                    ""
            );
            case "admin:players" -> switchAdminView(AdminView.PLAYERS, "");
            case "admin:players-global" -> switchAdminView(AdminView.PLAYER_GLOBAL, "");
            case "admin:channels" -> switchAdminView(AdminView.CHANNELS, "");
            case "admin:teams" -> switchAdminView(AdminView.TEAMS, "");
            case "admin:outposts" -> switchAdminView(AdminView.OUTPOSTS, "");
            case "admin:maintenance" -> switchAdminView(AdminView.MAINTENANCE, "");
            case "admin:maintenance:configpacks" ->
                    switchAdminView(AdminView.CONFIG_PACKS, "");
            case "admin:danger" -> switchAdminView(AdminView.DANGER, "");
            case "admin:noop" -> switchAdminView(adminParent(adminView), adminTarget);
            case "admin:maintenance:prices" -> executeAdminCommand(
                    actor,
                    "910 admin resetprices",
                    AdminView.MAINTENANCE,
                    ""
            );
            case "admin:maintenance:catalog" -> executeAdminCommand(
                    actor,
                    "910 admin catalog sync",
                    AdminView.MAINTENANCE,
                    ""
            );
            case "admin:maintenance:reload" -> executeAdminCommand(
                    actor,
                    "910 admin config reload",
                    AdminView.MAINTENANCE,
                    ""
            );
            case "admin:maintenance:rules" -> executeAdminCommand(
                    actor,
                    "910 admin unlockrules reload",
                    AdminView.MAINTENANCE,
                    ""
            );
            case "admin:maintenance:configpath" -> executeAdminCommand(
                    actor,
                    "910 admin config path",
                    AdminView.MAINTENANCE,
                    ""
            );
            case "admin:danger:reset" -> {
                if (!canDestructivelyManage(actor)) {
                    actor.sendSystemMessage(Component.literal("该操作需要更高等级的管理员权限。")
                            .withStyle(ChatFormatting.RED));
                    return;
                }
                executeAdminCommand(
                        actor,
                        "910 admin data reset confirm",
                        null,
                        ""
                );
            }
            case "admin:outposts:list" -> executeAdminCommand(
                    actor,
                    "910 admin stall list",
                    AdminView.OUTPOSTS,
                    ""
            );
            case "admin:outposts:nearest" -> executeAdminCommand(
                    actor,
                    "910 admin stall nearest",
                    AdminView.OUTPOSTS,
                    ""
            );
            case "admin:outposts:tp-nearest" -> executeAdminCommand(
                    actor,
                    "910 admin stall tp-nearest",
                    AdminView.OUTPOSTS,
                    ""
            );
            case "admin:outposts:select" ->
                    switchAdminView(AdminView.OUTPOST_LIST, "");
            case "admin:outposts:locate-structure" -> executeAdminCommand(
                    actor,
                    "910 admin stall locate",
                    AdminView.OUTPOSTS,
                    ""
            );
            case "admin:outposts:tp-structure" -> executeAdminCommand(
                    actor,
                    "910 admin stall tp-structure",
                    AdminView.OUTPOSTS,
                    ""
            );
            case "admin:outposts:refresh" -> executeAdminCommand(
                    actor,
                    "910 admin stall refresh",
                    AdminView.OUTPOSTS,
                    ""
            );
            case "admin:outpost-teleport" -> executeAdminCommand(
                    actor,
                    "910 admin stall tp " + adminTarget,
                    AdminView.OUTPOST_LIST,
                    ""
            );
            case "admin:players-global:bookall" -> executeAdminCommand(
                    actor,
                    "910 admin bookall",
                    AdminView.PLAYER_GLOBAL,
                    ""
            );
            case "admin:players-global:grantall" -> executeAdminCommand(
                    actor,
                    "910 admin grantall @a",
                    AdminView.PLAYER_GLOBAL,
                    ""
            );
            case "admin:players-global:guide" -> executeAdminCommand(
                    actor,
                    "910 admin guide @a",
                    AdminView.PLAYER_GLOBAL,
                    ""
            );
            case "admin:team-disband:confirm" -> executeAdminCommand(
                    actor,
                    "910 admin team disband " + adminTarget + " confirm",
                    AdminView.TEAMS,
                    ""
            );
            case "admin:player-channel-grant" -> handlePlayerChannelGrant(actor);
            case "admin:team-member-add" -> handleTeamMemberAction(actor, "add");
            case "admin:team-member-remove" -> handleTeamMemberAction(actor, "remove");
            case "admin:team-member-promote" -> handleTeamMemberAction(actor, "admin");
            case "admin:team-member-demote" -> handleTeamMemberAction(actor, "member");
            case "admin:team-member-founder" -> handleTeamMemberAction(actor, "founder");
            case "admin:team-channel-unlock" -> handleTeamChannelAction(actor, true);
            case "admin:team-channel-relock" -> handleTeamChannelAction(actor, false);
            case "admin:config-pack-enable" -> executeAdminCommand(
                    actor,
                    "910 admin config enable " + adminTarget,
                    AdminView.CONFIG_PACK_ACTIONS,
                    adminTarget
            );
            case "admin:config-pack-disable" -> executeAdminCommand(
                    actor,
                    "910 admin config disable " + adminTarget,
                    AdminView.CONFIG_PACK_ACTIONS,
                    adminTarget
            );
            default -> handleAdminObjectAction(actor, command);
        }
    }

    private void handleAdminObjectAction(ServerPlayer actor, String command) {
        if (command.startsWith("admin:player:")) {
            String value = command.substring("admin:player:".length());
            int separator = value.indexOf(':');
            String playerId = separator < 0 ? value : value.substring(0, separator);
            String action = separator < 0 ? "" : value.substring(separator + 1);
            ServerPlayer target = onlinePlayer(playerId);
            if (target == null) {
                actor.sendSystemMessage(Component.literal("该玩家已经离线，请重新选择在线玩家。")
                        .withStyle(ChatFormatting.YELLOW));
                switchAdminView(AdminView.PLAYERS, "");
                return;
            }
            String name = target.getGameProfile().name();
            switch (action) {
                case "" -> switchAdminView(AdminView.PLAYER_ACTIONS, playerId);
                case "grant" -> executeAdminCommand(
                        actor,
                        "910 admin access grant " + name,
                        AdminView.PLAYER_ACTIONS,
                        playerId
                );
                case "revoke" -> executeAdminCommand(
                        actor,
                        "910 admin access revoke " + name,
                        AdminView.PLAYER_ACTIONS,
                        playerId
                );
                case "terminal" -> executeAdminCommand(
                        actor,
                        "910 admin book " + name,
                        AdminView.PLAYER_ACTIONS,
                        playerId
                );
                case "guide" -> {
                    TownMarketMod.runNextTick(actor, () -> openAdmin(
                            target,
                            AdminView.OVERVIEW,
                            ""
                    ));
                }
                case "grantall" -> executeAdminCommand(
                        actor,
                        "910 admin grantall " + name,
                        AdminView.PLAYER_ACTIONS,
                        playerId
                );
                case "channels" -> switchAdminView(AdminView.PLAYER_CHANNELS, playerId);
                default -> { }
            }
            return;
        }
        if (command.startsWith("admin:channel:")) {
            String value = command.substring("admin:channel:".length());
            int separator = value.indexOf(':');
            String channel = separator < 0 ? value : value.substring(0, separator);
            String action = separator < 0 ? "" : value.substring(separator + 1);
            if (action.isBlank()) {
                switchAdminView(AdminView.CHANNEL_ACTIONS, channel);
            } else if (action.equals("unlock")) {
                executeAdminCommand(
                        actor,
                        "910 admin unlock " + channel,
                        AdminView.CHANNEL_ACTIONS,
                        channel
                );
            } else if (action.equals("relock")) {
                executeAdminCommand(
                        actor,
                        "910 admin relock " + channel,
                        AdminView.CHANNEL_ACTIONS,
                        channel
                );
            }
            return;
        }
        if (command.startsWith("admin:team:")) {
            String value = command.substring("admin:team:".length());
            int separator = value.indexOf(':');
            String teamId = separator < 0 ? value : value.substring(0, separator);
            String action = separator < 0 ? "" : value.substring(separator + 1);
            if (action.isBlank()) {
                switchAdminView(AdminView.TEAM_ACTIONS, teamId);
            } else if (action.equals("amount:set") || action.equals("amount:add")) {
                openAdminNextTick(
                        actor,
                        AdminView.TEAM_AMOUNT,
                        teamId + "|" + (action.endsWith("add") ? "add" : "set")
                );
            } else if (action.equals("info")) {
                executeAdminCommand(
                        actor,
                        "910 admin team info " + teamId,
                        AdminView.TEAM_ACTIONS,
                        teamId
                );
            } else if (action.equals("members")) {
                switchAdminView(AdminView.TEAM_MEMBERS, teamId);
            } else if (action.equals("book")) {
                executeAdminCommand(
                        actor,
                        "910 admin team book " + teamId + " @a",
                        AdminView.TEAM_ACTIONS,
                        teamId
                );
            } else if (action.equals("channels")) {
                switchAdminView(AdminView.TEAM_CHANNELS, teamId);
            } else if (action.equals("resetprices")) {
                executeAdminCommand(
                        actor,
                        "910 admin team resetprices " + teamId,
                        AdminView.TEAM_ACTIONS,
                        teamId
                );
            } else if (action.equals("disband")) {
                switchAdminView(AdminView.TEAM_DISBAND, teamId);
            }
            return;
        }
        if (command.startsWith("admin:team-member:")) {
            String value = command.substring("admin:team-member:".length());
            int separator = value.indexOf(':');
            if (separator > 0) {
                switchAdminView(
                        AdminView.TEAM_MEMBER_ACTIONS,
                        value.substring(0, separator) + "|" + value.substring(separator + 1)
                );
            }
            return;
        }
        if (command.startsWith("admin:team-channel:")) {
            String value = command.substring("admin:team-channel:".length());
            int separator = value.indexOf(':');
            if (separator > 0) {
                switchAdminView(
                        AdminView.TEAM_CHANNEL_ACTIONS,
                        value.substring(0, separator) + "|" + value.substring(separator + 1)
                );
            }
            return;
        }
        if (command.startsWith("admin:player-channel:")) {
            String value = command.substring("admin:player-channel:".length());
            int separator = value.indexOf(':');
            if (separator > 0) {
                switchAdminView(
                        AdminView.PLAYER_CHANNEL_ACTIONS,
                        value.substring(0, separator) + "|" + value.substring(separator + 1)
                );
            }
            return;
        }
        if (command.startsWith("admin:config-pack:")) {
            switchAdminView(
                    AdminView.CONFIG_PACK_ACTIONS,
                    command.substring("admin:config-pack:".length())
            );
            return;
        }
        if (command.startsWith("admin:outpost:")) {
            switchAdminView(
                    AdminView.OUTPOST_ACTIONS,
                    command.substring("admin:outpost:".length())
            );
        }
    }

    private void handlePlayerChannelGrant(ServerPlayer actor) {
        String[] parts = adminTarget.split("\\|", 2);
        if (parts.length != 2) {
            return;
        }
        ServerPlayer target = onlinePlayer(parts[0]);
        if (target == null) {
            switchAdminView(AdminView.PLAYERS, "");
            return;
        }
        executeAdminCommand(
                actor,
                "910 admin grant " + target.getGameProfile().name() + " " + parts[1],
                AdminView.PLAYER_CHANNEL_ACTIONS,
                adminTarget
        );
    }

    private void handleTeamMemberAction(ServerPlayer actor, String operation) {
        String[] parts = adminTarget.split("\\|", 2);
        if (parts.length != 2) {
            return;
        }
        ServerPlayer target = onlinePlayer(parts[1]);
        if (target == null) {
            switchAdminView(AdminView.TEAM_MEMBERS, parts[0]);
            return;
        }
        String name = target.getGameProfile().name();
        String command = switch (operation) {
            case "add" -> "910 admin team add " + parts[0] + " " + name;
            case "remove" -> "910 admin team remove " + parts[0] + " " + name;
            default -> "910 admin team role " + parts[0] + " " + name + " " + operation;
        };
        executeAdminCommand(
                actor,
                command,
                AdminView.TEAM_MEMBER_ACTIONS,
                adminTarget
        );
    }

    private void handleTeamChannelAction(ServerPlayer actor, boolean unlock) {
        String[] parts = adminTarget.split("\\|", 2);
        if (parts.length != 2) {
            return;
        }
        executeAdminCommand(
                actor,
                "910 admin team " + (unlock ? "unlock " : "relock ")
                        + parts[0] + " " + parts[1],
                AdminView.TEAM_CHANNEL_ACTIONS,
                adminTarget
        );
    }

    private static void openAdminNextTick(
            ServerPlayer player,
            AdminView view,
            String target
    ) {
        player.closeContainer();
        TownMarketMod.runNextTick(player, () -> openAdmin(player, view, target));
    }

    private void executeAdminCommand(
            ServerPlayer player,
            String command,
            AdminView reopenView,
            String reopenTarget
    ) {
        var server = player.level().getServer();
        if (server != null) {
            server.getCommands().performPrefixedCommand(
                    player.createCommandSourceStack(),
                    command
            );
        }
        if (reopenView != null && player.containerMenu == this) {
            switchAdminView(reopenView, reopenTarget);
        }
    }

    void applyAdminAmount(ServerPlayer actor, int menuId, String operation, double amount) {
        if (actor != player
                || containerId != menuId
                || adminView != AdminView.TEAM_AMOUNT
                || !canManage(actor)
                || (!operation.equals("set") && !operation.equals("add"))
                || !Double.isFinite(amount)) {
            return;
        }
        int separator = adminTarget.indexOf('|');
        if (separator <= 0) {
            return;
        }
        String teamId = adminTarget.substring(0, separator);
        String expectedOperation = adminTarget.substring(separator + 1);
        if (!operation.equals(expectedOperation)) {
            return;
        }
        MarketState team = TownMarketMod.teamStore().teams.get(teamId);
        if (team == null) {
            actor.sendSystemMessage(Component.literal("团队不存在，余额操作已取消。")
                    .withStyle(ChatFormatting.RED));
            switchAdminView(AdminView.TEAMS, "");
            return;
        }
        double safeAmount = operation.equals("set")
                ? Math.max(0.0, Math.min(MarketState.MAX_BALANCE, amount))
                : Math.max(-MarketState.MAX_BALANCE, Math.min(MarketState.MAX_BALANCE, amount));
        TeamCommands.adminBalance(
                actor.createCommandSourceStack(),
                team.id,
                operation,
                safeAmount
        );
        openAdminNextTick(actor, AdminView.TEAM_ACTIONS, team.id);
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
        lore.add("说明：" + entry.description);
        lore.add(entry.command.startsWith("info:")
                ? "本章说明 · 不会修改数据"
                : entry.command.startsWith("admin:")
                        ? "管理员按钮 · 左键选择或执行"
                        : "左键执行 · 无需输入命令");
        return named(
                entry.icon,
                entry.label.isBlank()
                        ? playerActionLabel(entry.command)
                        : entry.label,
                lore.toArray(String[]::new)
        );
    }

    private static String playerActionLabel(String command) {
        return switch (command) {
            case "info:read-order" -> "阅读顺序";
            case "info:first-goal" -> "第一个目标";
            case "info:vendor-find" -> "寻找隐蔽前哨";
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

    private record Entry(String command, String description, Item icon, String label) {
        private Entry(String command, String description, Item icon) {
            this(command, description, icon, "");
        }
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

