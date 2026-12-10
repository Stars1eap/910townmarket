package com.starsleap.townmarket;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Unit;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

@Mod(TownMarketMod.MOD_ID)
public final class TownMarketMod {
    public static final String MOD_ID = "townmarket910";
    public static final String NAMESPACE = "townmarket910";
    public static final Logger LOGGER = LoggerFactory.getLogger("townmarket910");
    public static final String BOOK_NAME = "910菜市场终端";
    public static final String GUIDE_NAME = "910菜市场使用指南";
    private static final double UNBREAKABLE_SERVICE_COST = 25000.0;

    private static Path teamFile;
    private static Path configDirectory;
    private static Path economyFile;
    private static Path catalogFile;
    private static UnlockRules unlockRules;
    private static EconomyConfig economyConfig;
    private static MarketCatalog marketCatalog;
    private static ProcurementRules procurement = new ProcurementRules();
    private static TeamStore store;
    private static MarketState defaultMarket;
    private static MarketState market;
    private static boolean dirty;
    private static boolean aePresent;
    private static final Map<String, MarketView> MARKET_RETURN_VIEWS = new HashMap<>();
    private static final Map<String, PreparedTrade> PREPARED_TRADES = new HashMap<>();

    public TownMarketMod(IEventBus modBus) {
        ModBlocks.register(modBus);
        ModBlockEntities.register(modBus);
        ModEntities.register(modBus);
        ModStructures.register(modBus);
        ModItems.register(modBus);
        ModMenus.register(modBus);
        TerminalAssemblyRecipe.register(modBus);
        FriendRecipe.register(modBus);
        ModNetwork.register(modBus);
        configDirectory = null;
        teamFile = null;
        economyFile = null;
        catalogFile = null;
        unlockRules = new UnlockRules();
        economyConfig = new EconomyConfig();
        marketCatalog = new MarketCatalog();
        MarketState.configureEconomy(economyConfig);
        MarketState.configureCatalog(marketCatalog);
        PreparedFoodRecipes.clearCache();
        store = new TeamStore();
        defaultMarket = store.defaultTeam();
        market = defaultMarket;
        aePresent = ModList.get().isLoaded("ae2");
        if (aePresent) modBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) ->
                event.enqueueWork(AeIntegration::registerDevices));
        NeoForge.EVENT_BUS.addListener(TownMarketMod::registerCommands);
        NeoForge.EVENT_BUS.addListener(TownDefense::checkSpawn);
        NeoForge.EVENT_BUS.addListener(TownDefense::checkMobPosition);
        NeoForge.EVENT_BUS.addListener(TownDefense::protectResident);
        NeoForge.EVENT_BUS.addListener(TownDefense::checkGuardArrow);
        NeoForge.EVENT_BUS.addListener(TownMarketMod::onPlayerLogin);
        NeoForge.EVENT_BUS.addListener(SpecialFriend::copyDebitWitnesses);
        NeoForge.EVENT_BUS.addListener(ServerStory::copyWitnesses);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ServerStory::inspectDeliveryBox);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ServerStory::inspectWorksite);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ServerStory::inspectHarvest);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ServerStory::inspectAnimal);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, ServerStory::inspectPlacement);
        NeoForge.EVENT_BUS.addListener(TownMarketMod::onPlayerLogout);
        NeoForge.EVENT_BUS.addListener(TownMarketMod::onChangedDimension);
        NeoForge.EVENT_BUS.addListener(TownMarketMod::onServerTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, TownPopulation::onLoaded);
        NeoForge.EVENT_BUS.addListener(TownPopulation::onMoved);
        NeoForge.EVENT_BUS.addListener(VillageMarketEvents::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(TownMarketMod::onAdvancement);
        NeoForge.EVENT_BUS.addListener(TownMarketMod::onItemPickup);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, TownMarketMod::onItemFished);
        NeoForge.EVENT_BUS.addListener(TownMarketMod::onItemCrafted);
        NeoForge.EVENT_BUS.addListener(SkinAutoMapper::onLogin);
        NeoForge.EVENT_BUS.addListener(SkinAutoMapper::onServerTick);
        NeoForge.EVENT_BUS.addListener(TownMarketMod::onLevelLoad);
        NeoForge.EVENT_BUS.addListener(TownMarketMod::onServerStarted);
        NeoForge.EVENT_BUS.addListener(TownMarketMod::onServerStopping);
        NeoForge.EVENT_BUS.addListener(PriceHintEvents::onItemTooltip);
        LOGGER.info(
                "Town market loaded: teams={}, defaultBalance={}",
                store.teams.size(),
                store.defaultTeam().balance
        );
    }

    private static void registerCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(
                Commands.literal("sethome")
                        .executes(context -> {
                            context.getSource().getServer().getCommands().performPrefixedCommand(
                                    context.getSource(),
                                    "home set home"
                            );
                            return 1;
                        })
                        .then(Commands.argument("name", StringArgumentType.word())
                                .executes(context -> {
                                    context.getSource().getServer().getCommands().performPrefixedCommand(
                                            context.getSource(),
                                            "home set " + StringArgumentType.getString(context, "name")
                                    );
                                    return 1;
                                }))
        );
        dispatcher.register(
                Commands.literal("delhome")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .executes(context -> {
                                    context.getSource().getServer().getCommands().performPrefixedCommand(
                                            context.getSource(),
                                            "home remove " + StringArgumentType.getString(context, "name")
                                    );
                                    return 1;
                                }))
        );
        dispatcher.register(
                Commands.literal("homes").executes(context -> {
                    context.getSource().getServer().getCommands().performPrefixedCommand(
                            context.getSource(),
                            "home list"
                    );
                    return 1;
                })
        );
        dispatcher.register(
                Commands.literal("910")
                        .executes(context -> {
                            sendMenu(context.getSource().getPlayerOrException());
                            return 1;
                        })
                        .then(Commands.literal("townmarket").executes(context -> {
                            openTerminal(context.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("guide").executes(context -> {
                            sendGuide(context.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("admin")
                                .requires(source -> source.permissions().hasPermission(
                                        Permissions.COMMANDS_GAMEMASTER
                                ))
                                .executes(context -> {
                                    context.getSource().sendSuccess(
                                            () -> Component.literal(
                                                    "910 管理员命令\n"
                                                            + "/910 admin guide - 打开管理员指南\n"
                                                            + "/910 admin stall locate|tp-structure|refresh - 管理主世界城镇\n"
                                                            + "/910 admin book <玩家> - 发放终端\n"
                                                            + "/910 admin bookall - 给在线玩家发终端\n"
                                                            + "/910 admin access grant|revoke <玩家>\n"
                                                            + "/910 admin grant <玩家> <渠道>\n"
                                                            + "/910 admin grantall <玩家>\n"
                                                            + "/910 admin balance <团队> set <数值>\n"
                                                            + "/910 admin team list - 团队列表\n"
                                                            + "/910 admin team info <团队>\n"
                                                            + "/910 admin team balance ...\n"
                                                            + "/910 admin data reset confirm - 清空当前世界数据\n"
                                                            + "/910 admin config ..."
                                            ),
                                            false
                                    );
                                    return 1;
                                })
                                .then(Commands.literal("guide")
                                        .executes(context -> {
                                            MarketGuideMenu.openAdmin(
                                                    context.getSource().getPlayerOrException()
                                            );
                                            return 1;
                                        })
                                        .then(Commands.argument("players", EntityArgument.players())
                                                .executes(context -> {
                                                    for (ServerPlayer target
                                                            : EntityArgument.getPlayers(context, "players")) {
                                                        MarketGuideMenu.openAdmin(target);
                                                    }
                                                    return 1;
                                                })))
                                .then(Commands.literal("book")
                                        .then(Commands.argument("players", EntityArgument.players())
                                                .executes(context -> {
                                                    int count = 0;
                                                    for (ServerPlayer target
                                                            : EntityArgument.getPlayers(context, "players")) {
                                                        adminGiveBook(target);
                                                        count++;
                                                    }
                                                    int granted = count;
                                                    context.getSource().sendSuccess(
                                                            () -> Component.literal(
                                                                    procurementEnabled()
                                                                            ? "已解除 " + granted + " 名玩家的采购权限限制。"
                                                                            : "已为 " + granted + " 名在线玩家发放 910菜市场终端。"
                                                            ),
                                                            true
                                                    );
                                                    return 1;
                                                })))
                                .then(Commands.literal("bookall").executes(context -> {
                                    int count = 0;
                                    for (ServerPlayer target : context.getSource().getServer()
                                            .getPlayerList().getPlayers()) {
                                        adminGiveBook(target);
                                        count++;
                                    }
                                    int granted = count;
                                    context.getSource().sendSuccess(
                                            () -> Component.literal(
                                                    procurementEnabled()
                                                            ? "已解除所有 " + granted + " 名在线玩家的采购权限限制。"
                                                            : "已为全部 " + granted + " 名在线玩家发放 910菜市场终端。"
                                            ),
                                            true
                                    );
                                    return 1;
                                }))
                                .then(Commands.literal("access")
                                        .then(Commands.literal("grant")
                                                .then(Commands.argument("players", EntityArgument.players())
                                                        .executes(context -> {
                                                            int count = 0;
                                                            for (ServerPlayer target
                                                                    : EntityArgument.getPlayers(context, "players")) {
                                                                adminGiveBook(target);
                                                                count++;
                                                            }
                                                            int granted = count;
                                                            context.getSource().sendSuccess(
                                                                    () -> Component.literal(
                                                                            procurementEnabled()
                                                                                    ? "已解除 " + granted + " 名玩家的采购权限限制。"
                                                                                    : "已授予 " + granted + " 名玩家当前存档的市场访问权。"
                                                                    ),
                                                                    true
                                                            );
                                                            return 1;
                                                        })))
                                        .then(Commands.literal("revoke")
                                                .then(Commands.argument("players", EntityArgument.players())
                                                        .executes(context -> {
                                                            int count = 0;
                                                            for (ServerPlayer target
                                                                    : EntityArgument.getPlayers(context, "players")) {
                                                                revokeMarketAccess(target);
                                                                count++;
                                                            }
                                                            int revoked = count;
                                                            context.getSource().sendSuccess(
                                                                    () -> Component.literal(
                                                                            "已撤销 " + revoked
                                                                                    + " 名玩家在本存档的市场访问权。"
                                                                    ),
                                                                    true
                                                            );
                                                            return 1;
                                                        }))))
                                .then(Commands.literal("grantall")
                                        .then(Commands.argument("players", EntityArgument.players())
                                                .executes(context -> {
                                                    int count = 0;
                                                    for (ServerPlayer target
                                                            : EntityArgument.getPlayers(context, "players")) {
                                                        adminGiveBook(target);
                                                        if (!hasGuideBook(target)) {
                                                            giveGuideBook(target);
                                                        }
                                                        target.sendSystemMessage(Component.literal(
                                                                "管理员已发放全部团队渠道、市场终端和指南。"
                                                        ).withStyle(ChatFormatting.GOLD));
                                                        count++;
                                                    }
                                                    unlockGlobally("all");
                                                    save();
                                                    int granted = count;
                                                    context.getSource().sendSuccess(
                                                            () -> Component.literal(
                                                                    "已为 " + granted
                                                                            + " 名玩家发书，并解锁全服全部渠道。"
                                                            ),
                                                            true
                                                    );
                                                    return 1;
                                                })))
                                .then(Commands.literal("grant")
                                        .then(Commands.argument("players", EntityArgument.players())
                                                .then(Commands.argument("channel", StringArgumentType.word())
                                                        .suggests(TownMarketMod::suggestChannels)
                                                        .executes(context -> grantChannel(
                                                                context,
                                                                StringArgumentType.getString(context, "channel")
                                                        )))))
                                .then(Commands.literal("stage")
                                        .then(Commands.argument("stage", StringArgumentType.word())
                                                .suggests((context, builder) -> {
                                                    for (String stage : stageOrder()) {
                                                        builder.suggest(stage);
                                                    }
                                                    builder.suggest("all");
                                                    return builder.buildFuture();
                                                })
                                                .executes(context -> unlockChannel(
                                                        context.getSource(),
                                                        StringArgumentType.getString(context, "stage")
                                                ))))
                                .then(Commands.literal("unlock")
                                        .then(Commands.argument("channel", StringArgumentType.word())
                                                .suggests(TownMarketMod::suggestChannels)
                                                .executes(context -> unlockChannel(
                                                        context.getSource(),
                                                        StringArgumentType.getString(context, "channel")
                                                ))))
                                .then(Commands.literal("relock")
                                        .then(Commands.argument("channel", StringArgumentType.word())
                                                .suggests((context, builder) -> {
                                                    for (String channel : allChannels()) {
                                                        if (!channel.equals("basic")) {
                                                            builder.suggest(channel);
                                                        }
                                                    }
                                                    return builder.buildFuture();
                                                })
                                                .executes(context -> {
                                                    String channel = resolveChannel(
                                                            StringArgumentType.getString(context, "channel")
                                                    );
                                                    if (channel.isBlank()) {
                                                        context.getSource().sendFailure(
                                                                Component.literal("未知渠道，可用："
                                                                        + String.join(", ", allChannels()))
                                                        );
                                                        return 0;
                                                    }
                                                    if (!relockGlobally(channel)) {
                                                        context.getSource().sendFailure(
                                                                Component.literal("basic 渠道不能撤销。")
                                                        );
                                                        return 0;
                                                    }
                                                    save();
                                                    context.getSource().sendSuccess(
                                                            () -> Component.literal(
                                                                    "已撤销全服渠道：" + channelDisplay(channel)
                                                            ),
                                                            true
                                                    );
                                                    return 1;
                                                })))
                                .then(Commands.literal("balance")
                                        .then(Commands.literal("get").executes(context -> {
                                            context.getSource().sendSuccess(
                                                    () -> Component.literal(
                                                            "默认小镇余额：" + money(market.balance)
                                                    ),
                                                    false
                                            );
                                            return 1;
                                        }))
                                        .then(Commands.literal("set")
                                                .then(Commands.argument(
                                                        "amount",
                                                        DoubleArgumentType.doubleArg(
                                                                0.0,
                                                                MarketState.MAX_BALANCE
                                                        )
                                                )
                                                        .executes(context -> {
                                                            market.setBalance(
                                                                    DoubleArgumentType.getDouble(
                                                                            context, "amount"
                                                                    )
                                                            );
                                                            save();
                                                            context.getSource().sendSuccess(
                                                                    () -> Component.literal(
                                                                            "默认小镇余额设为 " + money(market.balance)
                                                                    ),
                                                                    true
                                                            );
                                                            return 1;
                                                        })))
                                        .then(Commands.literal("add")
                                                .then(Commands.argument(
                                                        "amount",
                                                        DoubleArgumentType.doubleArg(
                                                                0.01,
                                                                MarketState.MAX_BALANCE
                                                        )
                                                )
                                                        .executes(context -> {
                                                            market.addBalance(
                                                                    DoubleArgumentType.getDouble(
                                                                            context, "amount"
                                                                    )
                                                            );
                                                            save();
                                                            context.getSource().sendSuccess(
                                                                    () -> Component.literal(
                                                                            "默认小镇余额增加至 "
                                                                                    + money(market.balance)
                                                                    ),
                                                                    true
                                                            );
                                                            return 1;
                                                        })))
                                        .then(Commands.argument("team", StringArgumentType.word())
                                                .suggests(TownMarketMod::suggestTeams)
                                                .then(Commands.literal("get").executes(context ->
                                                        TeamCommands.adminBalance(
                                                                context.getSource(),
                                                                StringArgumentType.getString(context, "team"),
                                                                "get",
                                                                0.0
                                                        )))
                                                .then(Commands.literal("set")
                                                        .then(Commands.argument(
                                                                "amount",
                                                                DoubleArgumentType.doubleArg(0.0)
                                                        ).executes(context ->
                                                                TeamCommands.adminBalance(
                                                                        context.getSource(),
                                                                        StringArgumentType.getString(context, "team"),
                                                                        "set",
                                                                        DoubleArgumentType.getDouble(
                                                                                context,
                                                                                "amount"
                                                                        )
                                                                ))))
                                                .then(Commands.literal("add")
                                                        .then(Commands.argument(
                                                                "amount",
                                                                DoubleArgumentType.doubleArg(-1_000_000.0, 1_000_000.0)
                                                        ).executes(context ->
                                                                TeamCommands.adminBalance(
                                                                        context.getSource(),
                                                                        StringArgumentType.getString(context, "team"),
                                                                        "add",
                                                                        DoubleArgumentType.getDouble(
                                                                                context,
                                                                                "amount"
                                                                        )
                                                                ))))))
                                .then(Commands.literal("resetprices").executes(context -> {
                                    for (MarketState team : store.teams.values()) {
                                        for (MarketState.PriceData price : team.prices.values()) {
                                            price.base = 0.0;
                                            price.multiplier = 1.0;
                                            price.boughtToday = 0;
                                            price.soldToday = 0;
                                        }
                                    }
                                    save();
                                    context.getSource().sendSuccess(
                                            () -> Component.literal("所有市场价格已恢复基础值。"),
                                            true
                                    );
                                    return 1;
                                }))
                                .then(Commands.literal("catalog")
                                        .then(Commands.literal("sync").executes(context -> {
                                            if (procurementEnabled()) {
                                                context.getSource().sendFailure(Component.literal(
                                                        "前瞻目录由本世界配置维护。可用 /910 admin unlockrules reload 重载。"));
                                                return 0;
                                            }
                                            int added = marketCatalog.syncInstalledItems(catalogFile);
                                            MarketState.configureCatalog(marketCatalog);
                                            context.getSource().sendSuccess(
                                                    () -> Component.literal(
                                                            "已同步当前整合包的物品到商品目录，新增 "
                                                                    + added
                                                                    + " 项。管理员可在 catalog JSON 中调整启用状态和基础价。"
                                                    ),
                                                    true
                                            );
                                            return 1;
                                        })))
                                .then(Commands.literal("data")
                                        .requires(source -> source.permissions().hasPermission(
                                                Permissions.COMMANDS_ADMIN
                                        ))
                                        .then(Commands.literal("reset")
                                                .then(Commands.literal("confirm").executes(context -> {
                                                    if (teamFile == null) {
                                                        context.getSource().sendFailure(
                                                                Component.literal("当前世界数据尚未加载。")
                                                        );
                                                        return 0;
                                                    }
                                                    if (Files.isRegularFile(teamFile)) {
                                                        Path backup = teamFile.resolveSibling(
                                                                "teams.json.reset-"
                                                                        + System.currentTimeMillis()
                                                        );
                                                        try {
                                                            Files.copy(
                                                                    teamFile,
                                                                    backup,
                                                                    StandardCopyOption.REPLACE_EXISTING
                                                            );
                                                        } catch (Exception exception) {
                                                            context.getSource().sendFailure(
                                                                    Component.literal(
                                                                            "无法创建重置备份，操作已取消："
                                                                                    + exception.getMessage()
                                                                    )
                                                            );
                                                            return 0;
                                                        }
                                                    }
                                                    store = new TeamStore();
                                                    defaultMarket = store.defaultTeam();
                                                    market = defaultMarket;
                                                    MARKET_RETURN_VIEWS.clear();
                                                    dirty = false;
                                                    for (ServerPlayer online : context.getSource()
                                                            .getServer()
                                                            .getPlayerList()
                                                            .getPlayers()) {
                                                        if (online.containerMenu instanceof TownMarketMenu) {
                                                            online.closeContainer();
                                                        }
                                                    }
                                                    save();
                                                    context.getSource().sendSuccess(
                                                            () -> Component.literal(
                                                                    "已清空当前世界的团队、余额、订单和终端授权。"
                                                                            + "旧终端物品不会再自动补发。"
                                                            ),
                                                            true
                                                    );
                                                    return 1;
                                                }))))
                                .then(Commands.literal("status").executes(context -> {
                                    String channels = store.globalUnlockedChannels.stream()
                                            .map(TownMarketMod::channelName)
                                            .sorted()
                                            .reduce((left, right) -> left + "、" + right)
                                            .orElse("无");
                                    int members = store.teams.values().stream()
                                            .mapToInt(team -> team.memberRoles.size())
                                            .sum();
                                    int orders = store.teams.values().stream()
                                            .mapToInt(team -> team.orders.size())
                                            .sum();
                                    context.getSource().sendSuccess(
                                            () -> Component.literal(
                                                    "910菜市场状态\n"
                                                            + "存档数据：" + teamFile + "\n"
                                                            + "团队数：" + store.teams.size() + "\n"
                                                            + "成员记录：" + members + "\n"
                                                            + "已授权玩家：" + store.authorizedPlayers.size() + "\n"
                                                            + "已配置商品：" + marketCatalog.items.size() + "\n"
                                                            + "全服渠道：" + channels + "\n"
                                                            + "待送达订单：" + orders
                                            ),
                                            false
                                    );
                                    return 1;
                                })))
        );
        CommandNode<CommandSourceStack> marketCommands = Commands.literal("townmarket")
                .then(Commands.literal("contacts").executes(context -> {
                    TownVisits.openJournal(context.getSource().getPlayerOrException());
                    return 1;
                }))
                        .executes(context -> {
                            openTerminal(context.getSource().getPlayerOrException());
                            return 1;
                        })
                        .then(Commands.literal("guide").executes(context -> {
                            sendGuide(context.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("gui")
                                .executes(context -> {
                                    ServerPlayer player = context.getSource().getPlayerOrException();
                                    if (requireMarketBook(player)) {
                                        MarketMenu.open(player, "all", 1, false);
                                    }
                                    return 1;
                                })
                                .then(Commands.argument("category", StringArgumentType.word())
                                        .executes(context -> {
                                            ServerPlayer player = context.getSource().getPlayerOrException();
                                            if (requireMarketBook(player)) {
                                                MarketMenu.open(
                                                        player,
                                                        MarketCatalog.normalizeGroup(
                                                                StringArgumentType.getString(context, "category")
                                                        ),
                                                        1,
                                                        false
                                                );
                                            }
                                            return 1;
                                        })
                                        .then(Commands.argument("page", IntegerArgumentType.integer(1, 999))
                                                .executes(context -> {
                                                    ServerPlayer player = context.getSource().getPlayerOrException();
                                                    if (requireMarketBook(player)) {
                                                        MarketMenu.open(
                                                                player,
                                                                MarketCatalog.normalizeGroup(
                                                                        StringArgumentType.getString(context, "category")
                                                                ),
                                                                IntegerArgumentType.getInteger(context, "page"),
                                                                false
                                                        );
                                                    }
                                                    return 1;
                                                }))))
                        .then(Commands.literal("gui-mod")
                                .then(Commands.argument("mod", StringArgumentType.word())
                                        .executes(context -> {
                                            ServerPlayer player = context.getSource().getPlayerOrException();
                                            if (requireMarketBook(player)) {
                                                MarketMenu.open(
                                                        player,
                                                        "mod:" + StringArgumentType.getString(context, "mod"),
                                                        1,
                                                        false
                                                );
                                            }
                                            return 1;
                                        })))
                        .then(Commands.literal("team-manage").executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            if (!requireMarketBook(player)) {
                                return 0;
                            }
                            if (player.containerMenu instanceof MarketMenu menu) {
                                menu.rememberCurrentView();
                            }
                            player.closeContainer();
                            runNextTick(player, () -> TeamManageMenu.open(player));
                            return 1;
                        }))
                        .then(Commands.literal("set-category")
                                .then(Commands.argument("category", StringArgumentType.word())
                                        .executes(context -> {
                                            MarketMenu.setCategory(
                                                    context.getSource().getPlayerOrException(),
                                                    StringArgumentType.getString(context, "category")
                                            );
                                            return 1;
                                        })))
                        .then(Commands.literal("set-mod")
                                .then(Commands.argument("mod", StringArgumentType.word())
                                        .executes(context -> {
                                            MarketMenu.setCategory(
                                                    context.getSource().getPlayerOrException(),
                                                    "mod:" + StringArgumentType.getString(context, "mod")
                                            );
                                            return 1;
                                        })))
                        .then(Commands.literal("live-search")
                                .executes(context -> {
                                    MarketMenu.updateLiveSearch(
                                            context.getSource().getPlayerOrException(),
                                            ""
                                    );
                                    return 1;
                                })
                                .then(Commands.argument("query", StringArgumentType.greedyString())
                                        .executes(context -> {
                                            MarketMenu.updateLiveSearch(
                                                    context.getSource().getPlayerOrException(),
                                                    StringArgumentType.getString(context, "query")
                                            );
                                            return 1;
                                        })))
                        .then(Commands.literal("toggle-filter").executes(context -> {
                            MarketMenu.toggleLockedFilter(
                                    context.getSource().getPlayerOrException()
                            );
                            return 1;
                        }))
                        .then(Commands.literal("cycle-trade-filter").executes(context -> {
                            MarketMenu.cycleTradeFilter(
                                    context.getSource().getPlayerOrException()
                            );
                            return 1;
                        }))
                        .then(Commands.literal("balance").executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            if (!requireMarketBook(player)) {
                                return 0;
                            }
                            rollDay(player);
                            MarketState team = marketFor(player);
                            player.sendSystemMessage(Component.literal(
                                    "团队“" + team.name + "”共享余额：" + money(team.balance)
                            ).withStyle(ChatFormatting.GOLD));
                            return 1;
                        }))
                        .then(Commands.literal("sell")
                                .then(Commands.literal("hand").executes(context -> {
                                    rejectDirectTrade(
                                            context.getSource().getPlayerOrException(),
                                            "出售"
                                    );
                                    return 1;
                                }))
                                .then(Commands.literal("all").executes(context -> {
                                    rejectDirectTrade(
                                            context.getSource().getPlayerOrException(),
                                            "出售"
                                    );
                                    return 1;
                                }))
                                .then(Commands.literal("slot")
                                        .then(Commands.argument(
                                                "slot",
                                                IntegerArgumentType.integer(0, 35)
                                        ).then(Commands.argument(
                                                "count",
                                                IntegerArgumentType.integer(1, 64)
                                        ).executes(context -> {
                                            rejectDirectTrade(
                                                    context.getSource().getPlayerOrException(),
                                                    "出售"
                                            );
                                            return 1;
                                        })))))
                        .then(Commands.literal("return-buy").executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            if (!requireReturningMarket(player)) {
                                return 0;
                            }
                            player.closeContainer();
                            runNextTick(
                                    player,
                                    () -> openReturningMarket(player)
                            );
                            return 1;
                        }))
                        .then(Commands.literal("prepare-buy")
                                .then(Commands.argument("item", StringArgumentType.string())
                                        .executes(context -> prepareBuy(
                                                context.getSource().getPlayerOrException(),
                                                StringArgumentType.getString(context, "item")
                                        ) ? 1 : 0)))
                        .then(Commands.literal("confirm-buy")
                                .then(Commands.argument("item", StringArgumentType.string())
                                        .then(Commands.argument(
                                                "count",
                                                IntegerArgumentType.integer(1, 256)
                                        ).executes(context -> confirmBuy(
                                                context.getSource().getPlayerOrException(),
                                                StringArgumentType.getString(context, "item"),
                                                IntegerArgumentType.getInteger(context, "count")
                                        ) ? 1 : 0))))
                        .then(Commands.literal("prepare-sell")
                                .then(Commands.argument(
                                        "slot",
                                        IntegerArgumentType.integer(0, 35)
                                ).executes(context -> prepareSell(
                                        context.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(context, "slot")
                                ) ? 1 : 0)))
                        .then(Commands.literal("confirm-sell")
                                .then(Commands.argument(
                                        "slot",
                                        IntegerArgumentType.integer(0, 35)
                                ).then(Commands.argument(
                                        "count",
                                        IntegerArgumentType.integer(1, 256)
                                ).executes(context -> confirmSell(
                                        context.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(context, "slot"),
                                        IntegerArgumentType.getInteger(context, "count")
                                ) ? 1 : 0))))
                        .then(Commands.literal("prepare-sell-all").executes(context ->
                                prepareSellAll(context.getSource().getPlayerOrException()) ? 1 : 0))
                        .then(Commands.literal("confirm-sell-all").executes(context ->
                                confirmSellAll(context.getSource().getPlayerOrException()) ? 1 : 0))
                        .then(Commands.literal("return-market").executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            if (!requireReturningMarket(player)) {
                                return 0;
                            }
                            player.closeContainer();
                            runNextTick(player, () -> openReturningMarket(player));
                            return 1;
                        }))
                        .then(Commands.literal("buy")
                                .then(Commands.argument("item", StringArgumentType.string())
                                        .suggests((context, builder) -> {
                                            for (Item item : BuiltInRegistries.ITEM) {
                                                Identifier id = BuiltInRegistries.ITEM.getKey(item);
                                                if (id != null && isTradableId(id.toString())) {
                                                    builder.suggest(id.toString());
                                                }
                                            }
                                            return builder.buildFuture();
                                        })
                                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 256))
                                                .executes(context -> {
                                                    rejectDirectTrade(
                                                            context.getSource().getPlayerOrException(),
                                                            "购买"
                                                    );
                                                    return 1;
                                                }))
                                        .executes(context -> {
                                            rejectDirectTrade(
                                                    context.getSource().getPlayerOrException(),
                                                    "购买"
                                            );
                                            return 1;
                                        })))
                        .then(Commands.literal("catalog")
                                .executes(context -> {
                                    sendCatalog(context.getSource().getPlayerOrException(), "all", 1);
                                    return 1;
                                })
                                .then(Commands.argument("category", StringArgumentType.word())
                                        .executes(context -> {
                                            sendCatalog(
                                                    context.getSource().getPlayerOrException(),
                                                    StringArgumentType.getString(context, "category"),
                                                    1
                                            );
                                            return 1;
                                        })
                                        .then(Commands.argument("page", IntegerArgumentType.integer(1, 999))
                                                .executes(context -> {
                                                    sendCatalog(
                                                            context.getSource().getPlayerOrException(),
                                                            StringArgumentType.getString(context, "category"),
                                                            IntegerArgumentType.getInteger(context, "page")
                                                    );
                                                    return 1;
                                                }))))
                        .then(Commands.literal("search")
                                .then(Commands.argument("query", StringArgumentType.greedyString())
                                        .executes(context -> {
                                            ServerPlayer player = context.getSource().getPlayerOrException();
                                            if (!requireMarketBook(player)) {
                                                return 0;
                                            }
                                            MarketMenu.openSearch(
                                                    player,
                                                    StringArgumentType.getString(context, "query")
                                            );
                                            return 1;
                                        })))
                        .then(Commands.literal("orders").executes(context -> {
                            sendOrders(context.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("view-orders").executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            if (MarketMenu.counterFor(player) != null) {
                                sendOrders(player);
                                return 1;
                            }
                            if (!requireMarketBook(player)) {
                                return 0;
                            }
                            player.closeContainer();
                            runNextTick(player, () -> sendOrders(player));
                            return 1;
                        }))
                        .then(Commands.literal("unlocks").executes(context -> {
                            sendUnlocks(context.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("service")
                                .then(Commands.literal("unbreakable").executes(context -> {
                                    makeHeldUnbreakable(context.getSource().getPlayerOrException());
                                    return 1;
                                })))
                        .then(Commands.literal("mailbox")
                                .then(Commands.literal("bind").executes(context -> {
                                    bindMailbox(context.getSource().getPlayerOrException());
                                    return 1;
                                }))
                                .then(Commands.literal("status").executes(context -> {
                                    mailboxStatus(context.getSource().getPlayerOrException());
                                    return 1;
                                }))
                                .then(Commands.literal("deliver").executes(context -> {
                                    ServerPlayer player = context.getSource().getPlayerOrException();
                                    if (!requireMarketBook(player)) {
                                        return 0;
                                    }
                                    rollDay(player);
                                    int delivered = deliverToMailbox(
                                            marketFor(player),
                                            player.level().getServer()
                                    );
                                    player.sendSystemMessage(Component.literal(
                                            delivered == 0
                                                    ? "没有可投递的订单。请确认订单已到期、邮箱已绑定，并且邮箱收到红石信号。"
                                                    : "已向公共邮箱投递 " + delivered + " 件物品。"
                                    ).withStyle(delivered == 0 ? ChatFormatting.RED : ChatFormatting.GREEN));
                                    return 1;
                                }))
                                .then(Commands.literal("sell").executes(context -> {
                                    sellMailbox(context.getSource().getPlayerOrException());
                                    return 1;
                                })))
                        .then(Commands.literal("collect").executes(context -> {
                            collectOrders(context.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("collect-ui").executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            if (MarketMenu.counterFor(player) != null) {
                                collectOrders(player);
                                return 1;
                            }
                            if (!requireMarketBook(player)) {
                                return 0;
                            }
                            player.closeContainer();
                            runNextTick(player, () -> collectOrders(player));
                            return 1;
                        }))
                .build();
        CommandNode<CommandSourceStack> officialMarket = dispatcher.getRoot()
                .getChild("910")
                .getChild("townmarket");
        marketCommands.getChildren().forEach(officialMarket::addChild);
        VendorService.register(dispatcher);
        VillageMarketCommands.register(dispatcher);
        TeamCommands.register(dispatcher);
        if (aePresent) {
            AeIntegration.register(dispatcher);
        }
    }

    // Server-thread session state, never inherited by another world or written to disk.
    private static final java.util.Set<java.util.UUID> PLAYERS_IN_TOWN = new java.util.HashSet<>();

    private static final Map<java.util.UUID, TownRegionPresence> REGION_PRESENCE = new HashMap<>();

    private static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        REGION_PRESENCE.remove(event.getEntity().getUUID());
        PLAYERS_IN_TOWN.remove(event.getEntity().getUUID());
        TownVisits.logout(event.getEntity().getUUID());
        if (aePresent && event.getEntity() instanceof ServerPlayer p) AeIntegration.closeWarehouseQuote(p);
    }

    private static void updateTownPresence(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        BlockPos origin = MarketOutpostWorldgen.resolvedOrigin(overworld);
        if (origin == null) return; // Location is resolved asynchronously on world startup.
        MarketTownHeightGrid terrain = MarketOutpostWorldgen.compactTerrain(overworld);
        int extent = terrain == null ? MarketTownHeightGrid.LEGACY_EXTENT : terrain.extent();
        boolean hasCheckpoints = terrain != null && terrain.landscaped();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            BlockPos position = player.blockPosition();
            if (player.level() == overworld && TownTerritory.contains(origin.getX(), origin.getZ(), extent,
                    position.getX(), position.getZ())) {
                if (PLAYERS_IN_TOWN.add(player.getUUID())) {
                    TownVisits.sync(player, hasCheckpoints && !TownVisits.registered(player)
                            ? (terrain.gateTown() ? TownVisitPayload.ENTER_GATE_REGISTRATION : TownVisitPayload.ENTER_UNREGISTERED)
                            : TownVisitPayload.ENTER_REGISTERED);
                }
            } else {
                PLAYERS_IN_TOWN.remove(player.getUUID());
            }
            if (hasCheckpoints) TownVisits.checkEntry(overworld, player);
        }
    }

    private static void updateTownRegions(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        var index = TownNpcLoader.currentRegions(overworld);
        if (index == null) return;
        BlockPos origin = MarketOutpostWorldgen.resolvedOrigin(overworld);
        if (origin == null) return;
        MarketTownHeightGrid terrain = MarketOutpostWorldgen.compactTerrain(overworld);
        int extent = terrain == null ? MarketTownHeightGrid.LEGACY_EXTENT : terrain.extent();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level() != overworld || player.isSpectator()
                    || !NetworkRegistry.hasChannel(player.connection, TownRegionPayload.TYPE.id())) continue;
            int x = player.getBlockX(), z = player.getBlockZ();
            TownRegion region = TownRegion.NONE;
            if (TownTerritory.contains(origin.getX(), origin.getZ(), extent, x, z)) {
                int surface = terrain == null ? origin.getY() : terrain.surfaceY(x, z);
                region = index.sample(x - origin.getX(), player.getBlockY(), z - origin.getZ(), surface);
            }
            var presence = REGION_PRESENCE.get(player.getUUID());
            if (presence == null) {
                if (region == TownRegion.NONE) continue;
                presence = new TownRegionPresence();
                REGION_PRESENCE.put(player.getUUID(), presence);
            }
            TownRegion announcement = presence.sample(region, overworld.getGameTime());
            if (announcement != TownRegion.NONE) PacketDistributor.sendToPlayer(player, new TownRegionPayload(announcement));
        }
    }

    private static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SpecialFriend.onLogin(player);
            ServerStory.onLogin(player);
            TownVisits.sync(player, TownVisitPayload.SYNC_ONLY);
            MarketState team = store.teamFor(player.getUUID());
            boolean firstEntry = store.guideDeliveredPlayers.add(player.getUUID().toString());
            if (firstEntry && !hasGuideBook(player)) {
                giveGuideBook(player);
            }
            save();
            if (procurementEnabled()) {
                ProcurementService.observeMilestones(player);
            } else {
                upgradeLegacyTerminal(player);
            }
            if (store.hasTeam(player.getUUID())) {
                player.sendSystemMessage(Component.literal(
                        "当前 910 团队：" + team.name + " (" + team.id + ") · 身份："
                                + roleName(team.roleOf(player.getUUID().toString()))
                ).withStyle(ChatFormatting.AQUA));
            }
            player.sendSystemMessage(Component.literal(
                            "离线服皮肤：点击这里填写正版玩家 ID"
                    ).withStyle(style -> style
                            .withColor(ChatFormatting.LIGHT_PURPLE)
                            .withClickEvent(new ClickEvent.SuggestCommand("/skin set "))));
        }
    }

    private static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            MarketTownPlacement.prepare(level);
        }
    }

    private static void onServerStarted(ServerStartedEvent event) {
        loadWorldData(event.getServer());
        TownChapter.load(event.getServer());
        SpecialFriend.load(event.getServer());
        ServerStory.load(event.getServer());
        try {
            if (!procurementEnabled()) {
                initializeLegacyCatalog(event.getServer());
            }
        } catch (RuntimeException exception) {
            MarketState.configureCatalog(marketCatalog);
            LOGGER.error("910 market catalog valuation failed; keeping fallback prices", exception);
        }
        MarketOutpostWorldgen.recover(event.getServer());
    }

    private static void initializeLegacyCatalog(MinecraftServer server) {
        marketCatalog.ensureInitialGeneration(catalogFile);
        int added = marketCatalog.syncInstalledItems(catalogFile);
        int repriced = marketCatalog.revalueFromRecipes(server, catalogFile);
        marketCatalog.save(catalogFile);
        MarketState.configureCatalog(marketCatalog);
        MarketCatalog.warmIndexes();
        LOGGER.info("910 market catalog ready: items={}, newlyAdded={}, recipePriceUpdates={}",
                marketCatalog.items.size(), added, repriced);
    }

    private static void loadWorldData(MinecraftServer server) {
        MARKET_RETURN_VIEWS.clear();
        PREPARED_TRADES.clear();
        VendorService.reset();
        TownNpcLoader.reset();
        MarketOutpostWorldgen.reset();
        PLAYERS_IN_TOWN.clear();
        REGION_PRESENCE.clear();
        TownVisits.clear();
        SkinAutoMapper.reset();
        MarketCatalog.clearCache();
        MarketValuation.clearCache();
        Path worldData = server.getWorldPath(LevelResource.ROOT)
                .resolve("data")
                .resolve("townmarket910");
        Path worldFile = worldData.resolve("teams.json");
        configDirectory = worldData.resolve("config");
        economyFile = configDirectory.resolve("910-economy.json");
        try {
            procurement = ProcurementRules.load(configDirectory);
            catalogFile = procurementEnabled() ? ProcurementRules.catalogFile(configDirectory)
                    : configDirectory.resolve("910-market-catalog.json");
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to read the current world's 910 procurement settings", exception);
        }
        unlockRules = UnlockRules.loadDirectory(configDirectory);
        economyConfig = EconomyConfig.load(economyFile);
        marketCatalog = MarketCatalog.load(catalogFile);
        MarketState.configureEconomy(economyConfig);
        MarketState.configureCatalog(marketCatalog);
        PreparedFoodRecipes.clearCache();
        // Market, team, authorization and guide-delivery state is strictly
        // scoped to this server world. Gameplay configuration also lives under
        // the world so switching saves cannot carry rules or prices across.
        store = TeamStore.load(worldFile);
        teamFile = worldFile;
        defaultMarket = store.defaultTeam();
        market = defaultMarket;
        dirty = false;
    }

    private static void onServerStopping(ServerStoppingEvent event) {
        MarketOutpostWorldgen.stop(event.getServer());
        MarketOutpostDecorations.discardCanopyCleanups(event.getServer());
        save();
        TownChapter.close();
        SpecialFriend.reset();
        ServerStory.reset();
        if (aePresent) AeIntegration.resetWarehouseQuotes();
    }

    private static void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        MarketState market = marketFor(player);
        String advancement = event.getAdvancement().id().toString();
        market.recordAdvancement(advancement);
        dirty = true;
        if (procurementEnabled() && (ProcurementRules.FORTRESS.equals(advancement)
                || ProcurementRules.END_CITY.equals(advancement))) {
            ProcurementService.observeMilestones(player);
        }
        evaluateUnlocks(market, player);
    }

    private static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            REGION_PRESENCE.remove(player.getUUID());
            if (NetworkRegistry.hasChannel(player.connection, TownRegionPayload.TYPE.id())) {
                PacketDistributor.sendToPlayer(player, new TownRegionPayload(TownRegion.NONE));
            }
            MarketState market = marketFor(player);
            market.recordDimension(event.getTo().identifier().toString());
            dirty = true;
            evaluateUnlocks(market, player);
        }
    }

    private static void onItemPickup(ItemEntityPickupEvent.Post event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        int picked = Math.max(
                0,
                event.getOriginalStack().getCount() - event.getCurrentStack().getCount()
        );
        if (picked > 0) {
            recordAcquisition(player, event.getOriginalStack(), picked);
        }
    }

    private static void onItemFished(ItemFishedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ServerStory.inspectCatch(player, event);
        for (ItemStack stack : event.getDrops()) {
            recordAcquisition(player, stack, stack.getCount());
        }
    }

    private static void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ItemStack crafted = event.getCrafting();
            Identifier id = BuiltInRegistries.ITEM.getKey(crafted.getItem());
            if (id != null) {
                MarketState team = marketFor(player);
                team.recordCrafted(id.toString(), crafted.getCount());
                if (crafted.is(ModItems.MARKET_TERMINAL.get()) && !procurementEnabled()) {
                    authorizeMarketAccess(player);
                    TownChapter.recordTerminal(player);
                    player.sendSystemMessage(Component.literal(
                            "910菜市场终端已制作。右键打开市场，Shift+右键查看指南。"
                    ).withStyle(ChatFormatting.GREEN));
                    awardAdvancement(player, "root");
                }
                dirty = true;
            }
            recordAcquisition(player, crafted, crafted.getCount());
        }
    }

    private static void recordAcquisition(ServerPlayer player, ItemStack stack, long count) {
        if (stack.isEmpty() || count <= 0) {
            return;
        }
        MarketState market = marketFor(player);
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) {
            return;
        }
        String namespace = id.getNamespace();
        market.recordAcquisition(
                id.toString(), namespace, categoryOf(id.toString()), count
        );
        dirty = true;
        evaluateUnlocks(market, player);
    }

    private static int tickCounter;

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        MarketOutpostDecorations.cleanMarketCanopies(server);
        TownNpcLoader.tick(server);
        TownChapter.tick(server);
        updateTownPresence(server);
        if (tickCounter % 4 == 0) updateTownRegions(server);
        tickCounter++;
        if (tickCounter % 20 == 0) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) ServerStory.survey(player);
        }
        if (procurementEnabled() && tickCounter % 20 == 0) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                MarketMenu.refreshAjiuDay(player);
            }
        }
        if (tickCounter < 100) {
            return;
        }
        tickCounter = 0;
        long day = TownChapterRules.day(server.overworld().getOverworldClockTime());
        for (MarketState team : store.teams.values()) {
            dirty |= rollTeamDay(team, day);
            if (deliverToMailbox(team, server) > 0) {
                dirty = true;
            }
            evaluateUnlocks(team, server, null);
        }
        if (dirty) {
            save();
            dirty = false;
        }
    }

    private static void bindMailbox(ServerPlayer player) {
        if (!requireMarketBook(player)) {
            return;
        }
        MarketState market = marketFor(player);
        if (!market.canManage(player.getUUID().toString())) {
            player.sendSystemMessage(Component.literal("只有团队创始人或管理员可以绑定团队邮箱。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        if (!(player.pick(8.0, 1.0F, false) instanceof BlockHitResult hit)) {
            player.sendSystemMessage(Component.literal("请先看向要作为公共邮箱的箱子或木桶。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        BlockPos pos = hit.getBlockPos();
        BlockEntity blockEntity = player.level().getBlockEntity(pos);
        if (!(blockEntity instanceof Container)) {
            player.sendSystemMessage(Component.literal("目标不是可存放物品的容器。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        market.mailboxDimension = player.level().dimension().identifier().toString();
        market.mailboxX = pos.getX();
        market.mailboxY = pos.getY();
        market.mailboxZ = pos.getZ();
        save();
        player.sendSystemMessage(Component.literal(
                "公共邮箱已绑定到 " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()
                        + "。接到红石信号后，到期订单会自动送入；AE 输入总线可直接连接该容器。"
        ).withStyle(ChatFormatting.GREEN));
        awardAdvancement(player, "mailbox");
    }

    private static void mailboxStatus(ServerPlayer player) {
        if (!requireMarketBook(player)) {
            return;
        }
        MarketState market = marketFor(player);
        if (market.mailboxDimension == null || market.mailboxDimension.isBlank()) {
            player.sendSystemMessage(Component.literal("尚未绑定公共邮箱。")
                    .withStyle(ChatFormatting.YELLOW));
            return;
        }
        BlockPos pos = new BlockPos(market.mailboxX, market.mailboxY, market.mailboxZ);
        boolean powered = false;
        Identifier dimensionId = Identifier.tryParse(market.mailboxDimension);
        ServerLevel level = dimensionId == null
                ? null
                : player.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, dimensionId));
        if (level != null && level.isLoaded(pos)) {
            powered = level.hasNeighborSignal(pos);
        }
        player.sendSystemMessage(Component.literal(
                "公共邮箱：" + market.mailboxDimension + " @ "
                        + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()
                        + " · " + (powered ? "红石信号：有" : "红石信号：无")
        ).withStyle(powered ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
    }

    private static void sellMailbox(ServerPlayer player) {
        if (!requireMarketBook(player)) {
            return;
        }
        MarketState market = marketFor(player);
        rollDay(player);
        if (market.mailboxDimension == null || market.mailboxDimension.isBlank()) {
            player.sendSystemMessage(Component.literal("尚未绑定公共邮箱。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        Identifier dimensionId = Identifier.tryParse(market.mailboxDimension);
        ServerLevel level = dimensionId == null
                ? null
                : player.level().getServer().getLevel(
                        ResourceKey.create(Registries.DIMENSION, dimensionId)
                );
        BlockPos pos = new BlockPos(market.mailboxX, market.mailboxY, market.mailboxZ);
        if (level == null || !level.isLoaded(pos)) {
            player.sendSystemMessage(Component.literal("公共邮箱所在区块未加载。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        if (!level.hasNeighborSignal(pos)) {
            player.sendSystemMessage(Component.literal("公共邮箱没有红石信号，AE 结算未执行。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        if (!(level.getBlockEntity(pos) instanceof Container container)) {
            player.sendSystemMessage(Component.literal("绑定的公共邮箱不是有效容器。")
                    .withStyle(ChatFormatting.RED));
            return;
        }

        int totalCount = 0;
        double totalValue = 0.0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.isEmpty() || isMarketBook(stack) || !isTradable(stack)) {
                continue;
            }
            Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (itemId == null) {
                continue;
            }
            String id = itemId.toString();
            if (!canSellItem(player, id)) {
                continue;
            }
            long remaining = remainingDailySellLimit(player, id);
            int count = (int) Math.min(stack.getCount(), remaining);
            if (count <= 0) {
                continue;
            }
            double value = sellValue(
                    player,
                    market,
                    id,
                    stack.getMaxStackSize(),
                    count
            );
            market.recordSale(id, count, procurementEnabled());
            totalCount += count;
            totalValue += value;
            stack.shrink(count);
            if (stack.isEmpty()) {
                container.setItem(slot, ItemStack.EMPTY);
            }
        }
        if (totalCount > 0) {
            container.setChanged();
            market.addBalance(totalValue);
            save();
            player.sendSystemMessage(Component.literal(
                    "AE 邮箱结算：" + totalCount + " 件，获得 " + money(totalValue) + " 小镇币。"
            ).withStyle(ChatFormatting.GREEN));
            awardAdvancement(player, aePresent ? "ae_trade" : "first_sale");
        } else {
            player.sendSystemMessage(Component.literal("公共邮箱里没有可出售物品。")
                    .withStyle(ChatFormatting.YELLOW));
        }
    }

    private static int deliverToMailbox(MarketState market, MinecraftServer server) {
        if (market.mailboxDimension == null || market.mailboxDimension.isBlank()) {
            return 0;
        }
        Identifier dimensionId = Identifier.tryParse(market.mailboxDimension);
        if (dimensionId == null) {
            return 0;
        }
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, dimensionId));
        if (level == null) {
            return 0;
        }
        BlockPos pos = new BlockPos(market.mailboxX, market.mailboxY, market.mailboxZ);
        if (!level.isLoaded(pos) || !level.hasNeighborSignal(pos)) {
            return 0;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof Container container)) {
            return 0;
        }

        int delivered = 0;
        Iterator<MarketState.PendingOrder> iterator = market.orders.iterator();
        while (iterator.hasNext()) {
            MarketState.PendingOrder order = iterator.next();
            Identifier itemId = Identifier.tryParse(order.itemId);
            if (itemId == null) {
                iterator.remove();
                continue;
            }
            Item item = BuiltInRegistries.ITEM.getValue(itemId);
            if (item == Items.AIR) {
                // A paid order for an optional mod remains claimable when that item returns.
                continue;
            }

            int remaining = order.count;
            int insertedTotal = 0;
            while (remaining > 0) {
                int amount = Math.min(remaining, item.getDefaultInstance().getMaxStackSize());
                ItemStack stack = new ItemStack(item, amount);
                int remainingInStack = insertIntoContainer(container, stack);
                insertedTotal += amount - remainingInStack;
                remaining = remainingInStack + (remaining - amount);
                if (remainingInStack > 0) {
                    break;
                }
            }
            delivered += insertedTotal;
            order.count = remaining;
            if (order.count <= 0) {
                iterator.remove();
            }
        }
        if (delivered > 0) {
            save();
        }
        return delivered;
    }

    private static int insertIntoContainer(Container container, ItemStack stack) {
        int remaining = stack.getCount();
        for (int slot = 0; slot < container.getContainerSize() && remaining > 0; slot++) {
            ItemStack existing = container.getItem(slot);
            if (!existing.isEmpty()
                    && ItemStack.isSameItemSameComponents(existing, stack)
                    && existing.getCount() < existing.getMaxStackSize()) {
                int inserted = Math.min(remaining, existing.getMaxStackSize() - existing.getCount());
                existing.grow(inserted);
                remaining -= inserted;
            }
        }
        for (int slot = 0; slot < container.getContainerSize() && remaining > 0; slot++) {
            if (!container.getItem(slot).isEmpty()) {
                continue;
            }
            int inserted = Math.min(remaining, stack.getMaxStackSize());
            ItemStack copy = stack.copyWithCount(inserted);
            container.setItem(slot, copy);
            remaining -= inserted;
        }
        container.setChanged();
        return remaining;
    }

    private static void sendMenu(ServerPlayer player) {
        rollDay(player);
        awardAdvancement(player, "root");
        sendGuide(player);
    }

    private static void sellHand(ServerPlayer player) {
        if (!requireMarketBook(player)) {
            return;
        }
        MarketState market = marketFor(player);
        rollDay(player);
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty() || isMarketBook(stack) || !isTradable(stack)) {
            player.sendSystemMessage(Component.literal("主手没有可出售的物品。")
                    .withStyle(ChatFormatting.RED));
            return;
        }

        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String itemId = id.toString();
        if (!canSellItem(player, itemId)) {
            player.sendSystemMessage(Component.literal(
                    "市场不收购这件物品。只有基础渔获、作物、动物产品、矿物原料和料理成品可出售。"
            ).withStyle(ChatFormatting.RED));
            return;
        }
        long remaining = remainingDailySellLimit(player, itemId);
        int count = (int) Math.min(stack.getCount(), remaining);
        if (count <= 0) {
            player.sendSystemMessage(Component.literal("该物品今日出售额度已用完。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        double value = sellValue(
                player,
                market,
                itemId,
                stack.getMaxStackSize(),
                count
        );
        stack.shrink(count);
        market.addBalance(value);
        market.recordSale(itemId, count, procurementEnabled());
        save();
        player.sendSystemMessage(Component.literal(
                "已出售 " + stackName(itemId) + " ×" + count + "，获得 " + money(value) + " 小镇币。"
        ).withStyle(ChatFormatting.GREEN));
        awardAdvancement(player, "first_sale");
    }

    private static void sellInventorySlot(ServerPlayer player, int slot, int requested) {
        TownCounter counter = MarketMenu.counterFor(player);
        if (!requireTradeAccess(player)) {
            return;
        }
        if (slot < 0 || slot >= 36) {
            player.sendSystemMessage(Component.literal("背包槽位无效。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        MarketState market = marketFor(player);
        rollDay(player);
        Inventory inventory = player.getInventory();
        ItemStack stack = inventory.getItem(slot);
        if (stack.isEmpty() || isMarketBook(stack) || !isTradable(stack)) {
            player.sendSystemMessage(Component.literal("这个背包槽没有可出售物品。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null || !canTrade(player, id.toString(), false, counter)) {
            player.sendSystemMessage(Component.literal("市场不收购这件物品。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        long remaining = remainingDailySellLimit(player, id.toString());
        int count = (int) Math.min(Math.min(stack.getCount(), requested), remaining);
        if (count <= 0) {
            player.sendSystemMessage(Component.literal("该物品今日出售额度已用完。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        double value = sellValue(
                player,
                market,
                id.toString(),
                stack.getMaxStackSize(),
                count,
                counter
        );
        stack.shrink(count);
        if (stack.isEmpty()) {
            inventory.setItem(slot, ItemStack.EMPTY);
        }
        market.addBalance(value);
        market.recordSale(id.toString(), count, procurementEnabled());
        save();
        MarketMenu.refreshCounterTrade(player);
        player.sendSystemMessage(Component.literal(
                "已出售 " + stackName(id.toString()) + " ×" + count
                        + "，获得 " + money(value) + "。团队余额：" + money(market.balance)
        ).withStyle(ChatFormatting.GREEN));
        awardAdvancement(player, "first_sale");
    }

    private static void makeHeldUnbreakable(ServerPlayer player) {
        if (!requireMarketBook(player)) {
            return;
        }
        MarketState market = marketFor(player);
        rollDay(player);
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty() || !isTradable(stack) || stack.getMaxDamage() <= 0) {
            player.sendSystemMessage(Component.literal("请把需要改造的工具或武器拿在主手。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        if (stack.has(DataComponents.UNBREAKABLE)) {
            player.sendSystemMessage(Component.literal("这件物品已经无法破坏。")
                    .withStyle(ChatFormatting.YELLOW));
            return;
        }
        if (!market.spendBalance(UNBREAKABLE_SERVICE_COST)) {
            player.sendSystemMessage(Component.literal(
                    "共享余额不足：无法破坏改造需要 " + money(UNBREAKABLE_SERVICE_COST)
                            + "，当前 " + money(market.balance)
            ).withStyle(ChatFormatting.RED));
            return;
        }

        stack.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        save();
        player.sendSystemMessage(Component.literal(
                "改造完成：" + stack.getHoverName().getString()
                        + " 已获得“无法破坏”，共享余额剩余 " + money(market.balance)
        ).withStyle(ChatFormatting.GREEN));
        awardAdvancement(player, "unbreakable");
    }

    private static void sellAll(ServerPlayer player) {
        TownCounter counter = MarketMenu.counterFor(player);
        if (!requireTradeAccess(player)) {
            return;
        }
        MarketState market = marketFor(player);
        rollDay(player);
        Inventory inventory = player.getInventory();
        int totalItems = 0;
        double totalValue = 0.0;

        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty() || isMarketBook(stack) || !isTradable(stack)) {
                continue;
            }
            Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            String itemId = id.toString();
            if (!canTrade(player, itemId, false, counter)) {
                continue;
            }
            long remaining = remainingDailySellLimit(player, itemId);
            int count = (int) Math.min(stack.getCount(), remaining);
            if (count <= 0) {
                continue;
            }
            double value = sellValue(
                    player,
                    market,
                    itemId,
                    stack.getMaxStackSize(),
                    count,
                    counter
            );
            market.recordSale(itemId, count, procurementEnabled());
            totalItems += count;
            totalValue += value;
            stack.shrink(count);
            if (stack.isEmpty()) {
                inventory.setItem(slot, ItemStack.EMPTY);
            }
        }

        if (totalItems == 0) {
            player.sendSystemMessage(Component.literal("背包里没有可出售的资源。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        market.addBalance(totalValue);
        save();
        MarketMenu.refreshCounterTrade(player);
        player.sendSystemMessage(Component.literal(
                "已出售 " + totalItems + " 件可售资源，获得 " + money(totalValue) + " 小镇币。"
        ).withStyle(ChatFormatting.GREEN));
        awardAdvancement(player, "first_sale");
    }

    static boolean prepareBuy(ServerPlayer player, String rawItemId) {
        if (!requireTradeAccess(player)) {
            return false;
        }
        if (MarketMenu.refreshAjiuDay(player)) {
            player.sendSystemMessage(Component.literal("阿玖已经换货，请重新选择今日商品。")
                    .withStyle(ChatFormatting.YELLOW));
            return false;
        }
        TownCounter counter = MarketMenu.counterFor(player);
        AjiuStock stock = ajiuStockForPurchase(player, counter);
        Identifier id = Identifier.tryParse(rawItemId);
        if (id == null || !canTrade(player, id.toString(), true, counter)) {
            player.sendSystemMessage(Component.literal("这件商品当前不能购买。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        if (item == Items.AIR) {
            player.sendSystemMessage(Component.literal("找不到商品：" + rawItemId)
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        rollDay(player);
        int maximum = (int) Math.min(256, remainingDailyBuyLimit(player, id.toString(), counter));
        if (maximum <= 0) {
            player.sendSystemMessage(Component.literal("该商品今日库存或团队购买额度已用完。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        PREPARED_TRADES.put(
                player.getUUID().toString(),
                prepareTrade(player, id.toString(), -1, maximum, stock == null ? null : stock.day())
        );
        return true;
    }

    private static boolean confirmBuy(ServerPlayer player, String rawItemId, int count) {
        if (!requireTradeAccess(player)) {
            return false;
        }
        TownCounter counter = MarketMenu.counterFor(player);
        AjiuStock stock = ajiuStockForPurchase(player, counter);
        PreparedTrade prepared = PREPARED_TRADES.remove(player.getUUID().toString());
        Identifier id = Identifier.tryParse(rawItemId);
        if (!matchesPreparedTrade(player, prepared) || prepared.inventorySlot != -1
                || stock != null && !Objects.equals(prepared.ajiuDay(), stock.day())
                || id == null || !prepared.itemId.equals(id.toString())
                || count < 1 || count > prepared.maxCount) {
            MarketMenu.refreshAjiuDay(player);
            player.sendSystemMessage(Component.literal(
                    "购买确认已失效，请重新选择商品和数量。"
            ).withStyle(ChatFormatting.RED));
            return false;
        }
        rollDay(player);
        if (count > remainingDailyBuyLimit(player, id.toString(), counter)) {
            MarketMenu.refreshCounterTrade(player);
            player.sendSystemMessage(Component.literal("该商品今日库存或团队购买额度不足。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        return buyViaAeOrOrder(player, id.toString(), count);
    }

    static boolean prepareSell(ServerPlayer player, int slot) {
        if (!requireTradeAccess(player)) {
            return false;
        }
        if (slot < 0 || slot >= 36) {
            player.sendSystemMessage(Component.literal("背包槽位无效。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        ItemStack stack = player.getInventory().getItem(slot);
        Identifier id = stack.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null || !canTrade(player, id.toString(), false, MarketMenu.counterFor(player))) {
            player.sendSystemMessage(Component.literal("这个背包物品不能出售。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        rollDay(player);
        int maximum = (int) Math.min(stack.getCount(),
                remainingDailySellLimit(player, id.toString()));
        if (maximum <= 0) {
            player.sendSystemMessage(Component.literal("该物品今日出售额度已用完。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        PREPARED_TRADES.put(
                player.getUUID().toString(),
                prepareTrade(player, id.toString(), slot, maximum)
        );
        return true;
    }

    private static boolean confirmSell(ServerPlayer player, int slot, int count) {
        if (!requireTradeAccess(player)) {
            return false;
        }
        PreparedTrade prepared = PREPARED_TRADES.remove(player.getUUID().toString());
        ItemStack stack = player.getInventory().getItem(slot);
        Identifier id = stack.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!matchesPreparedTrade(player, prepared) || prepared.inventorySlot != slot || id == null
                || !prepared.itemId.equals(id.toString()) || count < 1
                || count > Math.min(prepared.maxCount, stack.getCount())) {
            player.sendSystemMessage(Component.literal(
                    "出售确认已失效，请重新选择物品和数量。"
            ).withStyle(ChatFormatting.RED));
            return false;
        }
        sellInventorySlot(player, slot, count);
        return true;
    }

    private static boolean prepareSellAll(ServerPlayer player) {
        if (!requireTradeAccess(player)) {
            return false;
        }
        rollDay(player);
        int available = 0;
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            Identifier id = stack.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id != null && canTrade(player, id.toString(), false, MarketMenu.counterFor(player))) {
                available += (int) Math.min(
                        stack.getCount(),
                        remainingDailySellLimit(player, id.toString())
                );
            }
        }
        if (available <= 0) {
            player.sendSystemMessage(Component.literal("背包里没有可出售物品。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        PREPARED_TRADES.put(
                player.getUUID().toString(),
                prepareTrade(player, "*", -1, available)
        );
        return true;
    }

    private static boolean confirmSellAll(ServerPlayer player) {
        if (!requireTradeAccess(player)) {
            return false;
        }
        PreparedTrade prepared = PREPARED_TRADES.remove(player.getUUID().toString());
        if (!matchesPreparedTrade(player, prepared) || !"*".equals(prepared.itemId)) {
            player.sendSystemMessage(Component.literal(
                    "出售确认已失效，请重新打开出售页面。"
            ).withStyle(ChatFormatting.RED));
            return false;
        }
        sellAll(player);
        return true;
    }

    private static void rejectDirectTrade(ServerPlayer player, String action) {
        player.sendSystemMessage(Component.literal(
                "为避免误操作，请从 910菜市场界面选择商品或背包物品，"
                        + "调整数量后点击“确认" + action + "”。"
        ).withStyle(ChatFormatting.YELLOW));
    }

    static boolean buy(ServerPlayer player, String rawItemId, int count) {
        TownCounter counter = MarketMenu.counterFor(player);
        if (count <= 0 || !requireTradeAccess(player)) {
            return false;
        }
        AjiuStock stock = ajiuStockForPurchase(player, counter);
        MarketState market = marketFor(player);
        rollDay(player);
        Identifier id = Identifier.tryParse(rawItemId);
        if (id == null || !isTradableId(id.toString())) {
            player.sendSystemMessage(Component.literal("物品 ID 无效或不允许交易：" + rawItemId)
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        if (!canTrade(player, id.toString(), true, counter)) {
            player.sendSystemMessage(Component.literal(procurementEnabled()
                    ? "该物品的采购资格尚未开放，或已保留给补给委托。"
                    : "这件物品只用于出售，或属于会破坏市场平衡的压缩物品，市场不出售。"
            )
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        if (item == Items.AIR) {
            player.sendSystemMessage(Component.literal("找不到物品：" + rawItemId)
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        long remaining = remainingDailyBuyLimit(player, id.toString(), counter);
        if (count > remaining) {
            player.sendSystemMessage(Component.literal(
                    "该商品今日库存或团队购买额度不足：剩余 " + remaining + " 个。"
            ).withStyle(ChatFormatting.RED));
            return false;
        }

        ItemStack prototype = item.getDefaultInstance();
        double cost = buyCost(player, id.toString(), prototype.getMaxStackSize(), count, counter);
        if (!market.spendBalance(cost)) {
            player.sendSystemMessage(Component.literal(
                    "共享余额不足：需要 " + money(cost) + "，当前 " + money(market.balance)
            ).withStyle(ChatFormatting.RED));
            return false;
        }

        if (stock != null && !stock.take(id.toString(), count)) {
            market.addBalance(cost);
            player.sendSystemMessage(Component.literal("阿玖的剩余库存不足，货款已退回。").withStyle(ChatFormatting.RED));
            return false;
        }

        MarketState.PendingOrder order = new MarketState.PendingOrder();
        order.itemId = id.toString();
        order.count = count;
        order.readyDay = 0L;
        market.orders.add(order);
        market.recordPurchase(id.toString(), count, procurementEnabled());
        save();
        if (stock == null) {
            MarketMenu.refreshCounterTrade(player);
        } else {
            for (ServerPlayer viewer : player.level().getServer().getPlayerList().getPlayers()) {
                MarketMenu.refreshAjiuStock(viewer);
            }
        }

        player.sendSystemMessage(Component.literal(
                "购买成功：" + prototype.getHoverName().getString() + " ×" + count
                        + "，花费 " + money(cost) + "，已立即进入待领取列表。"
        ).withStyle(ChatFormatting.GREEN));
        player.sendSystemMessage(Component.literal(
                "来源：团队共享订单。回到市场点击“领取”即可放入背包；"
                        + "如已绑定公共邮箱，也可由团队将订单投递到邮箱。"
        ).withStyle(ChatFormatting.GRAY));
        awardAdvancement(player, "first_order");
        return true;
    }

    private static void searchItems(ServerPlayer player, String query) {
        if (!requireMarketBook(player)) {
            return;
        }
        MarketState market = marketFor(player);
        rollDay(player);
        List<Item> matches = MarketCatalog.search(player, query);

        player.sendSystemMessage(Component.literal("搜索结果：" + query + "（" + matches.size() + "）")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        int shown = Math.min(matches.size(), 30);
        for (int index = 0; index < shown; index++) {
            Item item = matches.get(index);
            ItemStack stack = item.getDefaultInstance();
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            if (id == null) {
                continue;
            }
            if (procurementEnabled()) {
                sendProcurementQuote(player, market, id.toString(), "• " + stack.getHoverName().getString() + " [" + id + "]");
                continue;
            }
            boolean unlocked = canBuyItem(player, id.toString());
            double unitBuy = buyCost(player, id.toString(), stack.getMaxStackSize(), 1);
            double unitSell = sellValue(
                    player,
                    market,
                    id.toString(),
                    stack.getMaxStackSize(),
                    1
            );
            player.sendSystemMessage(Component.literal(
                    "• " + stack.getHoverName().getString()
                            + " [" + id + "]"
                            + (unlocked
                            ? " 买 " + money(unitBuy) + " / 卖 " + money(unitSell)
                            : " 未解锁 · 参考买入 " + money(unitBuy))
            ).withStyle(unlocked ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY));
        }
        if (matches.size() > shown) {
            player.sendSystemMessage(Component.literal("结果较多，请使用更具体的关键词。")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    private static void sendCatalog(ServerPlayer player, String category, int page) {
        if (!requireMarketBook(player)) {
            return;
        }
        MarketState market = marketFor(player);
        rollDay(player);
        String normalizedCategory = MarketCatalog.normalizeGroup(category);
        List<Item> items = MarketCatalog.itemsForGroup(player, normalizedCategory);

        int pageSize = 18;
        int pages = Math.max(1, (items.size() + pageSize - 1) / pageSize);
        int safePage = Math.min(page, pages);
        int start = (safePage - 1) * pageSize;
        int end = Math.min(items.size(), start + pageSize);

        player.sendSystemMessage(Component.literal(
                "市场目录 · " + MarketCatalog.label(normalizedCategory)
                        + " · 第 " + safePage + "/" + pages + " 页"
        ).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        player.sendSystemMessage(Component.literal("共享余额：" + money(market.balance))
                .withStyle(ChatFormatting.GREEN));

        for (int index = start; index < end; index++) {
            Item item = items.get(index);
            ItemStack stack = item.getDefaultInstance();
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            if (id == null) {
                continue;
            }
            if (procurementEnabled()) {
                sendProcurementQuote(player, market, id.toString(), "• " + stack.getHoverName().getString());
                continue;
            }
            boolean unlocked = canBuyItem(player, id.toString());
            double unitBuy = buyCost(player, id.toString(), stack.getMaxStackSize(), 1);
            double unitSell = sellValue(
                    player,
                    market,
                    id.toString(),
                    stack.getMaxStackSize(),
                    1
            );
            player.sendSystemMessage(Component.literal(
                    "• " + stack.getHoverName().getString()
                            + (unlocked
                            ? "  买 " + money(unitBuy)
                            + " / 卖 " + money(unitSell)
                            : "  [未解锁] 参考买入 " + money(unitBuy))
            ).withStyle(unlocked ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY));
        }

        if (safePage < pages) {
            String nextCategory = "all".equals(normalizedCategory) ? "" : " " + normalizedCategory;
            player.sendSystemMessage(Component.literal(
                    "下一页：/910 townmarket catalog" + nextCategory + " " + (safePage + 1)
            ).withStyle(ChatFormatting.GRAY));
        }
    }

    private static void sendProcurementQuote(ServerPlayer player, MarketState market, String itemId, String name) {
        boolean buying = dailyMarketLimit(itemId, true) > 0;
        boolean unlocked = isItemMarketUnlocked(player, itemId);
        double unit = procurementQuote(market, itemId, buying, 1, false);
        player.sendSystemMessage(Component.literal(name + (buying ? " · 采购 " : " · 回收 ") + money(unit)
                + (unlocked ? "" : " · 待解锁")).withStyle(unlocked ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY));
    }

    private static void sendUnlocks(ServerPlayer player) {
        if (procurementEnabled()) {
            sendGuide(player);
            return;
        }
        if (!requireMarketBook(player)) {
            return;
        }
        MarketState market = marketFor(player);
        player.sendSystemMessage(Component.literal(
                        "【" + market.name + "】团队已解锁渠道："
                )
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        player.sendSystemMessage(Component.literal(String.join(
                        "、", market.unlockedChannels.stream().map(TownMarketMod::channelName).toList()
                ))
                .withStyle(ChatFormatting.GREEN));
        List<String> progress = unlockRules.progress(market);
        if (!progress.isEmpty()) {
            player.sendSystemMessage(Component.literal("下一阶段条件：")
                    .withStyle(ChatFormatting.AQUA));
            for (String line : progress) {
                player.sendSystemMessage(Component.literal("• " + line)
                        .withStyle(ChatFormatting.GRAY));
            }
        }
    }

    static boolean isCategoryUnlocked(ServerPlayer player, String category) {
        String channel = requiredChannel(category);
        MarketState team = marketFor(player);
        return channel.isBlank()
                || team.unlockedChannels.contains(channel)
                || (channel.startsWith("module_ae_")
                && team.unlockedChannels.contains("module_ae"));
    }

    static String requiredChannel(String category) {
        return switch (category) {
            case "fish", "fishing" -> "fishing";
            case "animals", "products", "ranch", "beekeeping" -> "ranch";
            case "ores", "mining", "materials", "equipment" -> "mining";
            case "seeds", "crops", "food", "farming" -> "farming";
            case "prepared_food" -> "farming";
            case "furnishing", "furniture" -> "furnishing";
            case "architecture", "building" -> "architecture";
            case "exploration", "general" -> "exploration";
            case "wardrobe" -> "wardrobe";
            case "town_services" -> "town_services";
            case "ae2_processing" -> "module_ae_processing";
            case "ae2_network" -> "module_ae_network";
            case "ae2_automation" -> "module_ae_automation";
            case "storage" -> "module_storage";
            case "module_tools" -> "module_tools";
            case "weapons" -> "module_weapons";
            case "legend" -> "legend";
            default -> "";
        };
    }

    private static String channelName(String channel) {
        return switch (channel) {
            case "basic" -> "基础市场";
            case "fishing" -> "渔获渠道";
            case "ranch" -> "牧场渠道";
            case "mining" -> "矿工渠道";
            case "farming" -> "农庄与厨房渠道";
            case "furnishing" -> "家具陈设渠道";
            case "architecture" -> "城镇建材渠道";
            case "exploration" -> "自然探索渠道";
            case "wardrobe" -> "服饰护甲渠道";
            case "town_services" -> "城镇服务渠道";
            case "nether" -> "下界渠道";
            case "end" -> "末地渠道";
            case "legend" -> "终局渠道";
            case "module_ae_processing" -> "AE 压印与基础渠道";
            case "module_ae_network" -> "AE 网络与存储渠道";
            case "module_ae_automation" -> "AE 自动化渠道";
            case "module_storage" -> "精妙存储渠道";
            case "module_tools" -> "多功能工具渠道";
            case "module_weapons" -> "进阶武器渠道";
            default -> channel;
        };
    }

    private static String channelDisplay(String channel) {
        return channel.equals("all") ? "全部渠道" : channelName(channel);
    }

    private static void sendOrders(ServerPlayer player) {
        if (!requireTradeAccess(player)) {
            return;
        }
        MarketState market = marketFor(player);
        rollDay(player);
        if (market.orders.isEmpty()) {
            player.sendSystemMessage(Component.literal("当前没有待收货订单。")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        player.sendSystemMessage(Component.literal("公共待收件箱：")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        for (MarketState.PendingOrder order : market.orders) {
            player.sendSystemMessage(Component.literal(
                    "• " + stackName(order.itemId) + " ×" + order.count
                            + " · 待领取"
            ).withStyle(ChatFormatting.GREEN));
        }
        player.sendSystemMessage(Component.literal("[领取全部到背包]")
                .withStyle(style -> style
                        .withColor(ChatFormatting.AQUA)
                        .withClickEvent(new ClickEvent.RunCommand(
                                "/910 townmarket collect"
                        ))));
    }

    static void collectOrders(ServerPlayer player) {
        if (!requireTradeAccess(player)) {
            return;
        }
        MarketState market = marketFor(player);
        rollDay(player);
        int delivered = 0;
        Iterator<MarketState.PendingOrder> iterator = market.orders.iterator();
        while (iterator.hasNext()) {
            MarketState.PendingOrder order = iterator.next();
            Identifier id = Identifier.tryParse(order.itemId);
            if (id == null) {
                iterator.remove();
                continue;
            }
            Item item = BuiltInRegistries.ITEM.getValue(id);
            if (item == Items.AIR) {
                // A paid order for an optional mod remains claimable when that item returns.
                continue;
            }

            int remaining = order.count;
            while (remaining > 0) {
                int amount = Math.min(remaining, item.getDefaultInstance().getMaxStackSize());
                ItemStack stack = new ItemStack(item, amount);
                player.getInventory().add(stack);
                if (!stack.isEmpty()) {
                    player.drop(stack, false, Prediction.SERVER_ONLY);
                }
                remaining -= amount;
            }
            delivered += order.count;
            iterator.remove();
        }
        save();
        MarketMenu.refreshCounterTrade(player);

        if (delivered == 0) {
            player.sendSystemMessage(Component.literal("当前没有待领取订单。")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            player.sendSystemMessage(Component.literal(
                    "已领取 " + delivered + " 件物品到背包。"
            ).withStyle(ChatFormatting.GREEN));
            awardAdvancement(player, "first_collect");
        }
    }

    static void rollDay(ServerPlayer player) {
        MarketState market = marketFor(player);
        long day = marketDay(player);
        if (rollTeamDay(market, day)) {
            save();
        }
    }

    private static boolean rollTeamDay(MarketState team, long day) {
        boolean migrated = team.useCalendarSettlement(day);
        if (procurementEnabled()) {
            return team.rollProcurementDay(day, marketCatalog, procurement.pricing()) || migrated;
        }
        if (day <= team.currentDay) {
            return migrated;
        }
        team.rollDay(day);
        return true;
    }

    private static void save() {
        if (teamFile == null) {
            LOGGER.warn("Skipped 910 save before world data was loaded");
            return;
        }
        store.save(teamFile);
    }

    private static void evaluateUnlocks(MarketState team, ServerPlayer actor) {
        MinecraftServer server = actor == null ? null : actor.level().getServer();
        evaluateUnlocks(team, server, actor);
    }

    private static void evaluateUnlocks(
            MarketState team,
            MinecraftServer server,
            ServerPlayer actor
    ) {
        if (procurementEnabled()) {
            return;
        }
        List<String> unlocked = unlockRules.evaluate(team);
        if (unlocked.isEmpty()) {
            return;
        }
        save();
        for (String channel : unlocked) {
            if (server != null) {
                notifyTeam(
                        server,
                        team,
                        Component.literal(
                                "【910菜市场】团队“" + team.name + "”满足阶段条件，解锁："
                                        + channelName(channel)
                        ).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                );
            }
            if (actor != null) {
                awardAdvancement(actor, advancementForChannel(channel));
            }
        }
    }

    static int reloadUnlockRules(CommandSourceStack source) {
        if (procurementEnabled()) {
            try {
                marketCatalog = MarketCatalog.loadChecked(catalogFile);
            } catch (IOException | com.google.gson.JsonParseException exception) {
                LOGGER.warn("Could not reload this world's procurement catalog {}", catalogFile, exception);
                source.sendFailure(Component.literal("采购目录重载失败，继续使用当前目录。请检查本世界目录文件的 JSON。"));
                return 0;
            }
        } else {
            unlockRules = UnlockRules.loadDirectory(configDirectory);
            marketCatalog = MarketCatalog.load(catalogFile);
            marketCatalog.ensureInitialGeneration(catalogFile);
        }
        economyConfig = EconomyConfig.load(economyFile);
        MarketCatalog.clearCache();
        MarketState.configureEconomy(economyConfig);
        MarketState.configureCatalog(marketCatalog);
        MarketCatalog.warmIndexes();
        if (procurementEnabled()) {
            PREPARED_TRADES.clear();
            for (ServerPlayer online : source.getServer().getPlayerList().getPlayers()) {
                if (online.containerMenu instanceof MarketMenu) {
                    online.closeContainer();
                }
            }
            source.sendSuccess(() -> Component.literal("已重载本世界的采购目录与经济参数。可用商品 "
                    + procurementCatalogSize() + " 项。"), true);
            return 1;
        }
        source.sendSuccess(
                () -> Component.literal(
                        "阶段解锁规则已重载：" + unlockRules.channels.size()
                                + " 个渠道；经济参数和商品白名单已重载；目录 " + configDirectory
                ),
                true
        );
        for (MarketState team : store.teams.values()) {
            evaluateUnlocks(team, source.getServer(), null);
        }
        return 1;
    }

    static AjiuStock ajiuStock() {
        return store.ajiuStock();
    }

    static AjiuStock refreshAjiuStock(ServerPlayer player) {
        AjiuStock stock = ajiuStock();
        ServerLevel overworld = player.level().getServer().overworld();
        if (stock.refresh(overworld.getOverworldClockTime(), procurement.ajiuSettings(), overworld.getSeed(),
                (item, stage) -> isTradableId(item) && dailyMarketLimit(item, true) > 0
                        && stage.equals(marketCatalog.entry(item).procurementStage))) {
            save();
        }
        return stock;
    }

    private static AjiuStock ajiuStockForPurchase(ServerPlayer player, TownCounter counter) {
        return counter != null && counter.rotatesStock() ? refreshAjiuStock(player) : null;
    }

    static ProcurementRules procurementRules() {
        return procurement;
    }

    static boolean procurementEnabled() {
        return procurement.enabled();
    }

    static boolean procurementCatalogEmpty() {
        return procurementCatalogSize() == 0;
    }

    static long procurementCatalogSize() {
        return marketCatalog.items.keySet().stream().filter(TownMarketMod::isTradableId).count();
    }

    static boolean procurementStageHasGoods(String stage) {
        return marketCatalog.items.entrySet().stream()
                .anyMatch(entry -> stage.equals(entry.getValue().procurementStage) && isTradableId(entry.getKey()));
    }

    static TeamStore teamStore() {
        return store;
    }

    static Path configDirectory() {
        return configDirectory;
    }

    static EconomyConfig economyConfig() {
        return economyConfig == null ? new EconomyConfig() : economyConfig.effective();
    }

    static boolean setWarehouseGrant(ServerPlayer p, TeamWarehouse.Grant grant) {
        return !p.isSpectator() && TownVisits.registered(p) && store.setWarehouseGrant(teamFile, p.getUUID(), grant);
    }

    static boolean reconcileDeposit(java.util.UUID id, int observed, String operator, String evidence) {
        return store.reconcileDeposit(teamFile, id, observed, operator, evidence);
    }

    static boolean saveWarehouse() {
        return teamFile != null && store.save(teamFile);
    }

    static boolean saveTownProgress() {
        return teamFile != null && store.save(teamFile);
    }

    static boolean hasStorySettlement(java.util.UUID receipt) {
        return store.storySettlements != null && store.storySettlements.containsKey(receipt.toString());
    }

    static long marketDay(ServerPlayer player) {
        return TownChapterRules.day(player.level().getServer().overworld().getOverworldClockTime());
    }

    static boolean creditStorySettlement(ServerPlayer player, ServerStoryLedger.Receipt receipt) {
        long day = marketDay(player);
        MarketState original = store.storyMarket(receipt.account());
        if (original != null) rollTeamDay(original, day);
        return store.creditStory(teamFile, receipt, procurementEnabled(), day);
    }

    static MarketState nightMarketFor(ServerPlayer player) {
        var market = store.storyMarket(SpecialFriend.team(player));
        rollTeamDay(market, marketDay(player));
        return market;
    }

    static long nightMarketLineCents(ServerPlayer player, String itemId, int maxStackSize, int count) {
        MarketState market = nightMarketFor(player);
        long regular = Math.round(sellValue(player, market, itemId, maxStackSize, count) * 100);
        boolean listed = isTradableId(itemId);
        long value = listed && dailyMarketLimit(itemId, false) > 0 ? regular : Math.min(regular > 0 ? regular : 25L * count, 25L * count);
        if (!economyConfig().freeBuyChannel(itemId).isBlank()) return 0;
        if (listed && dailyMarketLimit(itemId, true) > 0) {
            double buy = procurementEnabled() ? procurementQuote(market, itemId, true, count, true)
                    : market.buyCost(itemId, maxStackSize, count);
            value = Math.min(value, Math.round(buy * 50));
        }
        return Math.max(0, value);
    }

    static long remainingNightMarketLimit(ServerPlayer player, String itemId) {
        long limit = isTradableId(itemId) && dailyMarketLimit(itemId, false) > 0 ? dailyMarketLimit(itemId, false) : 16L;
        return Math.max(0, limit - nightMarketFor(player).tradePrice(itemId, procurementEnabled()).soldToday
                - ServerStory.pendingMarketCount(player, itemId));
    }

    static MarketState marketFor(ServerPlayer player) {
        return store.teamFor(player.getUUID());
    }

    static MarketState marketForId(String playerId) {
        return store.teamForId(playerId);
    }

    static boolean finishGateRegistration(ServerPlayer player, TownVisitProfile.Identity identity, String name) {
        return store.finishGateRegistration(teamFile, player.getUUID(), player.getGameProfile().name(), identity, name);
    }

    static void saveTeamData() {
        save();
    }

    static void rememberMarketView(ServerPlayer player, String category, int page, String query, TownCounter counter) {
        MARKET_RETURN_VIEWS.put(player.getUUID().toString(), new MarketView(category, page, query, counter));
    }

    private static boolean requireReturningMarket(ServerPlayer player) {
        MarketView view = MARKET_RETURN_VIEWS.get(player.getUUID().toString());
        return view == null || view.counter() == null ? requireMarketBook(player) : requireCounter(player, view.counter());
    }

    static void openReturningMarket(ServerPlayer player) {
        if (!requireReturningMarket(player)) {
            return;
        }
        MarketView view = MARKET_RETURN_VIEWS.get(player.getUUID().toString());
        if (view == null) {
            MarketMenu.open(player, "all", 1, false);
            return;
        }
        MarketMenu.reopen(player, view.category(), view.page(), view.query(), view.counter());
    }

    static void runNextTick(ServerPlayer player, Runnable task) {
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            task.run();
        } else {
            server.execute(task);
        }
    }

    static void grantMarketBook(ServerPlayer target) {
        if (!procurementEnabled()) {
            adminGiveBook(target);
        }
    }

    static boolean isVendorDonatable(String itemId) {
        return MarketPolicy.isVendorContributionItem(itemId)
                && !itemId.toLowerCase(Locale.ROOT).contains("creative_");
    }

    static double vendorProgress(ServerPlayer player) {
        return store.vendorContributions.getOrDefault(player.getUUID().toString(), 0.0);
    }

    static boolean vendorRewarded(ServerPlayer player) {
        return store.vendorRewardedPlayers.contains(player.getUUID().toString());
    }

    static void grantTutorial(ServerPlayer target) {
        giveGuideBook(target);
    }

    static String roleDisplayName(String role) {
        return roleName(role);
    }

    static String displayChannelName(String channel) {
        return channelName(channel);
    }

    static UnlockRules unlockRules() {
        return unlockRules;
    }

    static boolean aeAvailable() {
        return aePresent;
    }

    private static void notifyTeam(MinecraftServer server, MarketState team, Component message) {
        for (ServerPlayer online : server.getPlayerList().getPlayers()) {
            if (team.isMember(online.getUUID().toString())) {
                online.sendSystemMessage(message);
            }
        }
    }

    private static String roleName(String role) {
        return switch (role) {
            case MarketState.FOUNDER -> "创始人";
            case MarketState.ADMIN -> "管理员";
            case MarketState.MEMBER -> "成员";
            default -> "访客";
        };
    }

    private static CompletableFuture<Suggestions> suggestChannels(
            CommandContext<CommandSourceStack> context,
            SuggestionsBuilder builder
    ) {
        for (String channel : allChannels()) {
            builder.suggest(channel);
        }
        builder.suggest("all");
        return builder.buildFuture();
    }

    private static CompletableFuture<Suggestions> suggestTeams(
            CommandContext<CommandSourceStack> context,
            SuggestionsBuilder builder
    ) {
        for (MarketState team : store.sortedTeams()) {
            builder.suggest(team.id);
            if (!team.name.isBlank() && !team.name.equals(team.id)) {
                builder.suggest(team.name);
            }
        }
        return builder.buildFuture();
    }

    private static int grantChannel(
            CommandContext<CommandSourceStack> context,
            String requestedChannel
    ) throws CommandSyntaxException {
        String channel = resolveChannel(requestedChannel);
        if (channel.isBlank()) {
            context.getSource().sendFailure(Component.literal(
                    "未知渠道，可用：" + String.join(", ", allChannels()) + ", all"
            ));
            return 0;
        }

        int count = 0;
        for (ServerPlayer target : EntityArgument.getPlayers(context, "players")) {
            MarketState market = marketFor(target);
            adminGiveBook(target);
            if (!hasGuideBook(target)) {
                giveGuideBook(target);
            }
            market.marketCrafters.add(target.getUUID().toString());
            target.sendSystemMessage(Component.literal(
                    "管理员已开放全服渠道：" + channelDisplay(channel)
                            + "。渠道属于全服共享，不是个人余额或私人市场。"
            ).withStyle(ChatFormatting.GOLD));
            count++;
        }

        unlockGlobally(channel);
        save();
        int granted = count;
        context.getSource().sendSuccess(
                () -> Component.literal(
                        "已为 " + granted + " 名玩家发书，并解锁全服渠道：" + channelDisplay(channel)
                ),
                true
        );
        return 1;
    }

    private static int unlockChannel(CommandSourceStack source, String requestedChannel) {
        String channel = resolveChannel(requestedChannel);
        if (channel.isBlank()) {
            source.sendFailure(Component.literal(
                    "未知渠道，可用：" + String.join(", ", allChannels()) + ", all"
            ));
            return 0;
        }
        unlockGlobally(channel);
        save();
        source.sendSuccess(
                () -> Component.literal("已永久解锁全服渠道：" + channelDisplay(channel)),
                true
        );
        return 1;
    }

    static String resolveChannel(String requestedChannel) {
        String value = requestedChannel.toLowerCase(Locale.ROOT);
        value = switch (value) {
            case "ae", "ae2", "ae_basic", "ae_processing", "module_ae_basic" ->
                    "module_ae_processing";
            case "ae_network", "ae2_network" -> "module_ae_network";
            case "ae_advanced", "ae_automation", "ae2_advanced" -> "module_ae_automation";
            case "storage", "sophisticated" -> "module_storage";
            case "tools", "tool" -> "module_tools";
            case "weapons", "weapon" -> "module_weapons";
            case "fish" -> "fishing";
            case "animal", "animals" -> "ranch";
            case "mine" -> "mining";
            default -> value;
        };
        return value.equals("all") || allChannels().contains(value) ? value : "";
    }

    static List<String> allChannels() {
        return List.of(
                "basic",
                "fishing",
                "ranch",
                "mining",
                "farming",
                "exploration",
                "nether",
                "end",
                "legend"
        );
    }

    static List<String> stageOrder() {
        return List.of(
                "mining",
                "farming",
                "fishing",
                "ranch",
                "exploration",
                "nether",
                "end",
                "legend"
        );
    }

    private static void unlockGlobally(String channel) {
        if (channel.equals("all")) {
            store.globalUnlockedChannels.addAll(allChannels());
        } else if (!channel.isBlank()) {
            store.globalUnlockedChannels.add(channel);
        }
        store.globalUnlockedChannels.add("basic");
        for (MarketState team : store.teams.values()) {
            if (channel.equals("all")) {
                team.manuallyLockedChannels.clear();
            } else {
                team.manuallyLockedChannels.remove(channel);
            }
            store.applyGlobalChannels(team);
        }
    }

    private static boolean relockGlobally(String channel) {
        if (channel.isBlank() || channel.equals("basic")) {
            return false;
        }
        if (channel.equals("all")) {
            store.globalUnlockedChannels.clear();
            store.globalUnlockedChannels.add("basic");
            for (MarketState team : store.teams.values()) {
                team.unlockedChannels.clear();
                team.unlockedChannels.add("basic");
                team.manuallyLockedChannels.addAll(allChannels());
                team.manuallyLockedChannels.remove("basic");
            }
            return true;
        }
        store.globalUnlockedChannels.remove(channel);
        for (MarketState team : store.teams.values()) {
            team.unlockedChannels.remove(channel);
            team.manuallyLockedChannels.add(channel);
        }
        return true;
    }

    private static void adminGiveBook(ServerPlayer target) {
        if (procurementEnabled()) {
            store.procurementSuspensions.remove(target.getUUID().toString());
            save();
            target.sendSystemMessage(Component.literal("管理员已解除采购权限限制。终端组装仍按团队资格办理。")
                    .withStyle(ChatFormatting.GOLD));
            return;
        }
        authorizeMarketAccess(target);
        save();
        if (!hasMarketBook(target)) {
            giveTerminal(target, true);
        } else {
            target.sendSystemMessage(Component.literal(
                    "管理员已确认你的 910菜市场终端使用权限。"
            ).withStyle(ChatFormatting.GOLD));
        }
    }

    private static void revokeMarketAccess(ServerPlayer target) {
        String playerId = target.getUUID().toString();
        if (procurementEnabled()) {
            store.procurementSuspensions.add(playerId);
            PREPARED_TRADES.remove(playerId);
            save();
            target.sendSystemMessage(Component.literal("管理员已暂停你的采购访问和终端组装。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        store.revokeAuthorization(target.getUUID());
        for (MarketState team : store.teams.values()) {
            team.marketCrafters.remove(playerId);
        }
        save();
        target.sendSystemMessage(Component.literal(
                "你在当前存档的 910菜市场访问权已被管理员撤销。"
        ).withStyle(ChatFormatting.RED));
    }

    private static boolean hasTerminalAccess(ServerPlayer player) {
        // Creative does not grant server permissions, and testing must not persist
        // authorization if the operator leaves Creative or loses operator access.
        return store.isAuthorized(player.getUUID()) || player.isCreative()
                && player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    private static boolean requireTradeAccess(ServerPlayer player) {
        TownCounter counter = MarketMenu.counterFor(player);
        return counter == null ? requireMarketBook(player) : requireCounter(player, counter);
    }

    private static boolean requireCounter(ServerPlayer player, TownCounter counter) {
        if (counter.canUse(player)) {
            return true;
        }
        player.sendSystemMessage(Component.literal("柜台会话已失效，请回到店主身边重新交谈。")
                .withStyle(ChatFormatting.RED));
        return false;
    }

    static boolean requireMarketBook(ServerPlayer player) {
        if (!TownVisits.requireRegistration(player)) return false;
        if (procurementEnabled()) {
            if (ProcurementService.canAssemble(player) && ProcurementService.hasTerminal(player)) {
                return true;
            }
            player.sendSystemMessage(Component.literal("远程采购需要持有阿玖工作台组装的本队终端，且采购权限有效。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        if (!hasMarketBook(player)) {
            player.sendSystemMessage(Component.literal(
                    "需要使用当前存档中的实体 910菜市场终端。"
                            + "掉落后不会自动补发，请重新制作或由团队管理员发放。"
            ).withStyle(ChatFormatting.RED));
            return false;
        }
        if (!store.hasTeam(player.getUUID())) {
            player.sendSystemMessage(Component.literal(
                    "请先创建或加入一个团队，再使用 910菜市场交易。"
            ).withStyle(ChatFormatting.RED));
            return false;
        }
        if (!hasTerminalAccess(player)) {
            player.sendSystemMessage(Component.literal(
                    "当前服务器存档没有你的 910菜市场授权。"
                            + "终端物品本身不提供跨存档或跨服权限，请在本服重新制作或联系团队管理员发放。"
            ).withStyle(ChatFormatting.RED));
            return false;
        }
        return true;
    }

    static void openTerminal(ServerPlayer player) {
        if (!TownVisits.requireRegistration(player)) return;
        MARKET_RETURN_VIEWS.remove(player.getUUID().toString());
        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();
            runNextTick(player, () -> openTerminal(player));
            return;
        }
        if (procurementEnabled()) {
            if (!requireMarketBook(player)) {
                ProcurementMenu.open(player, false);
                return;
            }
            if (procurementCatalogEmpty()) {
                player.sendSystemMessage(Component.literal("采购前瞻 · 本世界的商品目录为空。")
                        .withStyle(ChatFormatting.GOLD));
            }
            TerminalHomeMenu.open(player);
            return;
        }
        if (!hasMarketBook(player)) {
            sendCraftingHelp(player);
            return;
        }
        if (!hasTerminalAccess(player)) {
            player.sendSystemMessage(Component.literal(
                    "这个终端没有当前存档的服务器授权，不能打开市场。"
                            + "请在当前服务器重新制作，或由团队管理员发放。"
            ).withStyle(ChatFormatting.RED));
            return;
        }
        if (!store.hasTeam(player.getUUID())) {
            TeamSetupMenu.open(player);
            return;
        }
        TerminalHomeMenu.open(player);
    }

    private static void sendCraftingHelp(ServerPlayer player) {
        player.sendSystemMessage(Component.literal(
                "还没有 910菜市场终端。请在工作台合成，随后右键终端打开市场。"
        ).withStyle(ChatFormatting.GOLD));
        player.sendSystemMessage(Component.literal("工作台分步配方")
                .withStyle(ChatFormatting.YELLOW));
        player.sendSystemMessage(Component.literal(
                "终端主板：书1 + 钻石1 + 末影珍珠1 + 紫水晶碎片2"
        ).withStyle(ChatFormatting.AQUA));
        player.sendSystemMessage(Component.literal(
                "翡翠能源模块：绿宝石4 + 金锭1；精铁框架：铁锭4 + 金锭1"
        ).withStyle(ChatFormatting.AQUA));
        player.sendSystemMessage(Component.literal(
                "组装终端：主板1 + 能源模块2 + 精铁框架2"
        ).withStyle(ChatFormatting.AQUA));
        player.sendSystemMessage(Component.literal(
                "完整流程与阶段说明：右键《910菜市场使用指南》"
        ).withStyle(ChatFormatting.GRAY));
    }

    static MarketState marketState(ServerPlayer player) {
        return marketFor(player);
    }

    static String itemId(Item item) {
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        return id == null ? "" : id.toString();
    }

    static MarketCatalog.Entry catalogEntry(String itemId) {
        return marketCatalog.entry(itemId);
    }

    static String itemCategory(String itemId) {
        return categoryOf(itemId);
    }

    static String itemTierLabel(String itemId) {
        String channel = requiredChannel(categoryOf(itemId));
        if ("legend".equals(channel)) {
            return "终局";
        }
        if (channel.startsWith("module_ae_") || "module_storage".equals(channel)
                || "module_weapons".equals(channel)) {
            return "高阶";
        }
        MarketCatalog.Entry entry = marketCatalog.entry(itemId);
        double base = entry == null ? 0.0 : Math.max(0.0, entry.basePrice);
        if (base >= 2500.0) {
            return "高阶";
        }
        if (base >= 500.0) {
            return "进阶";
        }
        if (base >= 50.0) {
            return "常用";
        }
        return "入门";
    }

    static boolean isChannelUnlocked(ServerPlayer player, String channel) {
        return channel.isBlank()
                || channel.equals("basic")
                || marketFor(player).unlockedChannels.contains(channel);
    }

    static List<String> nextStageConditions(ServerPlayer player) {
        return procurementEnabled() ? ProcurementService.status(player) : unlockRules.progress(marketFor(player));
    }

    static void saveMarket() {
        save();
    }

    static double sellAeItems(ServerPlayer player, String itemId, int count, double value) {
        MarketState market = marketFor(player);
        market.addBalance(value);
        market.recordSale(itemId, count, procurementEnabled());
        save();
        awardAdvancement(player, "first_sale");
        awardAdvancement(player, aePresent ? "ae_trade" : "first_sale");
        return market.balance;
    }

    static boolean canUseItemInMarket(ServerPlayer player, String itemId) {
        return canBuyItem(player, itemId) || canSellItem(player, itemId);
    }

    static boolean canBuyItem(ServerPlayer player, String itemId) {
        if (!isTradableId(itemId)) {
            return false;
        }
        if (procurementEnabled()) {
            return dailyMarketLimit(itemId, true) > 0 && isItemMarketUnlocked(player, itemId);
        }
        if (MarketPolicy.isUnrefinedMineral(itemId)) {
            return false;
        }
        EconomyConfig config = economyConfig();
        String freeChannel = config.freeBuyChannel(itemId);
        if ("ae2:creative_energy_cell".equals(itemId)) {
            return !freeChannel.isBlank()
                    && marketFor(player).unlockedChannels.contains(freeChannel);
        }
        if (!freeChannel.isBlank()) {
            return marketFor(player).unlockedChannels.contains(freeChannel);
        }
        String category = categoryOf(itemId);
        if (!isItemMarketUnlocked(player, itemId)) {
            return false;
        }
        if (config.buyCategoryDenied(category)
                || config.compressedResourceBlock(category, itemId)) {
            return false;
        }
        return !itemId.contains("creative_")
                || marketFor(player).unlockedChannels.contains("legend");
    }

    static double buyCost(ServerPlayer player, String itemId, int maxStackSize, int count) {
        return buyCost(player, itemId, maxStackSize, count, null);
    }

    static double buyCost(ServerPlayer player, String itemId, int maxStackSize, int count, TownCounter counter) {
        if (procurementEnabled()) {
            return procurementQuote(marketFor(player), itemId, true, count, counter != null);
        }
        String freeChannel = economyConfig().freeBuyChannel(itemId);
        if (!freeChannel.isBlank()
                && marketFor(player).unlockedChannels.contains(freeChannel)) {
            return 0.0;
        }
        return marketFor(player).buyCost(itemId, maxStackSize, count);
    }

    static double sellValue(ServerPlayer player, MarketState market, String itemId, int maxStackSize, int count) {
        return sellValue(player, market, itemId, maxStackSize, count, null);
    }

    static double sellValue(ServerPlayer player, MarketState market, String itemId, int maxStackSize, int count,
                            TownCounter counter) {
        return procurementEnabled() ? procurementQuote(market, itemId, false, count, counter != null)
                : PreparedFoodRecipes.sellValue(player, market, itemId, maxStackSize, count);
    }

    private static double procurementQuote(MarketState market, String itemId, boolean buying, int count, boolean counter) {
        MarketCatalog.Entry entry = marketCatalog.entry(itemId);
        return procurement.tradeLimit(itemId, entry, buying) == 0 ? 0.0
                : ProcurementPricing.quoteCents(market.tradePrice(itemId, true), entry, procurement.pricing(),
                buying, count, counter) / 100.0;
    }

    static boolean canTrade(ServerPlayer player, String itemId, boolean buying, TownCounter counter) {
        if (counter == null) {
            return buying ? canBuyItem(player, itemId) : canSellItem(player, itemId);
        }
        return isTradableId(itemId) && dailyMarketLimit(itemId, buying) > 0 && counter.unlocked(player, itemId, buying);
    }

    static boolean canSellItem(ServerPlayer player, String itemId) {
        if (procurementEnabled()) {
            return dailyMarketLimit(itemId, false) > 0 && isItemMarketUnlocked(player, itemId);
        }
        if (!MarketPolicy.isSellable(itemId) || itemId.contains("creative_")) {
            return false;
        }
        String category = categoryOf(itemId);
        EconomyConfig config = economyConfig();
        return isItemMarketUnlocked(player, itemId)
                && !config.sellItemDenied(itemId);
    }

    private static int dailyMarketLimit(String itemId, boolean buying) {
        MarketCatalog.Entry entry = marketCatalog.entry(itemId);
        if (procurementEnabled()) {
            return procurement.tradeLimit(itemId, entry, buying);
        }
        double basePrice = entry == null ? 0.0 : entry.basePrice;
        return MarketQuota.dailyLimit(
                categoryOf(itemId),
                specialItemChannel(itemId),
                MarketPolicy.isStarterItem(itemId),
                basePrice
        );
    }

    static long remainingDailyBuyLimit(ServerPlayer player, String itemId) {
        return remainingDailyBuyLimit(player, itemId, null);
    }

    static long remainingDailyBuyLimit(ServerPlayer player, String itemId, TownCounter counter) {
        MarketState.PriceData price = marketFor(player).tradePrice(itemId, procurementEnabled());
        long teamLimit = Math.max(0L, dailyMarketLimit(itemId, true) - price.boughtToday);
        return counter != null && counter.rotatesStock() ? Math.min(teamLimit, ajiuStock().remaining(itemId)) : teamLimit;
    }

    static long remainingDailySellLimit(ServerPlayer player, String itemId) {
        MarketState.PriceData price = marketFor(player).tradePrice(itemId, procurementEnabled());
        return Math.max(0L, dailyMarketLimit(itemId, false) - price.soldToday
                - ServerStory.pendingMarketCount(player, itemId));
    }

    static boolean isItemMarketUnlocked(ServerPlayer player, String itemId) {
        if (procurementEnabled()) {
            MarketCatalog.Entry entry = catalogEntry(itemId);
            return entry != null && isTradableId(itemId) && ProcurementService.unlocked(player, entry.procurementStage);
        }
        String specialChannel = specialItemChannel(itemId);
        if (!specialChannel.isBlank()) {
            return isChannelUnlocked(player, specialChannel);
        }
        String category = categoryOf(itemId);
        if ("building".equals(category) || "architecture".equals(category)
                || "furniture".equals(category) || "furnishing".equals(category)) {
            return true;
        }
        return MarketPolicy.isStarterItem(itemId)
                || isCategoryUnlocked(player, category);
    }

    static String specialItemChannel(String itemId) {
        String path = itemId.toLowerCase(Locale.ROOT);
        path = path.contains(":") ? path.substring(path.indexOf(':') + 1) : path;
        if (path.equals("ender_pearl") || path.equals("ender_eye")
                || path.equals("end_stone") || path.equals("chorus_fruit")
                || path.equals("popped_chorus_fruit") || path.equals("shulker_shell")) {
            return "end";
        }
        if (path.equals("dragon_egg") || path.equals("dragon_breath")
                || path.equals("netherite_ingot") || path.equals("netherite_block")) {
            return "legend";
        }
        if (path.equals("blaze_rod") || path.equals("blaze_powder")
                || path.equals("ghast_tear") || path.equals("magma_cream")
                || path.equals("nether_wart") || path.equals("quartz")
                || path.equals("glowstone_dust") || path.equals("ancient_debris")
                || path.equals("netherite_scrap")) {
            return "nether";
        }
        return "";
    }

    static void awardExternal(ServerPlayer player, String advancement) {
        awardAdvancement(player, advancement);
    }

    static String formatMoney(double value) {
        return money(value);
    }

    static boolean aeConnected(ServerPlayer player) {
        return aePresent && AeIntegration.hasTerminal(player);
    }

    static boolean buyViaAeOrOrder(ServerPlayer player, String itemId, int count) {
        if (MarketMenu.counterFor(player) == null && aeConnected(player)) {
            return AeIntegration.buyItem(player, itemId, count);
        }
        return buy(player, itemId, count);
    }

    static boolean sellViaAe(ServerPlayer player, String itemId, int count) {
        return aeConnected(player) && AeIntegration.sellItem(player, itemId, count);
    }

    static void awardAdvancement(ServerPlayer player, String name) {
        awardAdvancement(player, name, "unlock");
    }

    static void awardAdvancement(ServerPlayer player, String name, String criterion) {
        if (name == null || name.isBlank()) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }
        var advancement = server.getAdvancements().get(
                Identifier.fromNamespaceAndPath(NAMESPACE, name)
        );
        if (advancement != null) {
            player.getAdvancements().award(advancement, criterion);
        }
    }

    private static String advancementForChannel(String channel) {
        return switch (channel) {
            case "fishing" -> "channel_fishing";
            case "ranch" -> "channel_ranch";
            case "mining" -> "channel_mining";
            case "module_storage" -> "module_storage";
            case "legend" -> "legend";
            default -> "";
        };
    }

    private static void giveGuideBook(ServerPlayer player) {
        ItemStack guide = new ItemStack(ModItems.GUIDE_BOOK.get());
        player.getInventory().add(guide);
        if (!guide.isEmpty()) {
            player.drop(guide, false, Prediction.SERVER_ONLY);
        }
        player.sendSystemMessage(Component.literal(
                "已收到《910菜市场使用指南》。右键查看命令。"
        ).withStyle(ChatFormatting.AQUA));
    }

    private static boolean hasGuideBook(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(ModItems.GUIDE_BOOK.get())) {
                return true;
            }
        }
        return false;
    }

    private static void giveTerminal(ServerPlayer player, boolean notify) {
        ItemStack terminal = new ItemStack(ModItems.MARKET_TERMINAL.get());
        player.getInventory().add(terminal);
        if (!terminal.isEmpty()) {
            player.drop(terminal, false, Prediction.SERVER_ONLY);
        }
        TownChapter.recordTerminal(player);
        if (notify) {
            player.sendSystemMessage(Component.literal(
                    "已收到 910菜市场终端。右键打开市场，Shift+右键查看指南。"
            ).withStyle(ChatFormatting.GREEN));
        }
    }

    private static boolean upgradeLegacyTerminal(ServerPlayer player) {
        // Preserve locally authorized legacy items without letting an old item
        // marker re-grant revoked access or grant it in a different save.
        if (!store.isAuthorized(player.getUUID())) return false;
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.is(Items.WRITTEN_BOOK)) {
                continue;
            }
            var marker = stack.get(DataComponents.CUSTOM_DATA);
            if (marker == null || !marker.copyTag().contains("910_townmarket_terminal")) {
                continue;
            }
            String name = stack.getHoverName().getString();
            if (!name.contains("910") || !name.contains("菜市场")) {
                continue;
            }
            stack.shrink(1);
            if (stack.isEmpty()) {
                inventory.setItem(slot, ItemStack.EMPTY);
            }
            giveTerminal(player, false);
            player.sendSystemMessage(Component.literal(
                    "旧版 910菜市场书已自动换成 910菜市场终端。"
            ).withStyle(ChatFormatting.GREEN));
            return true;
        }
        return false;
    }

    private static boolean hasMarketBook(ServerPlayer player) {
        return hasMarketTerminal(player);
    }

    private static void authorizeMarketAccess(ServerPlayer player) {
        String playerId = player.getUUID().toString();
        store.authorize(player.getUUID());
        marketFor(player).marketCrafters.add(playerId);
        dirty = true;
    }

    static boolean hasMarketTerminal(net.minecraft.world.entity.player.Player player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (isMarketBook(inventory.getItem(slot))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isMarketBook(ItemStack stack) {
        return stack.is(ModItems.MARKET_TERMINAL.get());
    }

    static void sendGuide(ServerPlayer player) {
        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();
            runNextTick(player, () -> sendGuide(player));
            return;
        }
        if (procurementEnabled()) {
            ProcurementMenu.open(player, false);
        } else {
            MarketGuideMenu.open(player, 0);
        }
    }

    private static boolean isTradable(ItemStack stack) {
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id != null && isTradableId(id.toString());
    }

    static boolean isTradableId(String id) {
        if (!procurementEnabled()) {
            return marketCatalog.contains(id) && isBaseTradableId(id);
        }
        return marketCatalog.hasProcurementItem(id, procurement, TownMarketMod::isRegisteredMarketItem);
    }

    private static boolean isRegisteredMarketItem(String id) {
        Identifier itemId = Identifier.tryParse(id);
        return itemId != null && BuiltInRegistries.ITEM.containsKey(itemId)
                && !id.contains("creative_") && isAllowedMarketId(id);
    }

    static boolean isBaseTradableId(String id) {
        return isAllowedMarketId(id) && MarketPolicy.isListed(id.toLowerCase(Locale.ROOT));
    }

    private static boolean isAllowedMarketId(String id) {
        String value = id.toLowerCase(Locale.ROOT);
        return !value.equals("minecraft:air")
                && !value.startsWith("townmarket910:")
                && !value.contains("shulker_box")
                && !value.contains("backpack")
                && !value.contains("bundle")
                && !value.endsWith("_spawn_egg")
                && !value.contains("spawner")
                && !value.contains("command_block")
                && !value.contains("structure_block")
                && !value.contains("structure_void")
                && !value.contains("jigsaw")
                && !value.contains("barrier")
                && !value.contains("debug_stick")
                && !value.contains("knowledge_book")
                && !value.contains("bedrock")
                && !value.contains("end_portal")
                && !value.contains("nether_portal")
                && !value.contains("reinforced_deepslate")
                && !value.contains("budding_amethyst")
                && !value.contains("petrified_oak_slab")
                && !value.contains("piston_head")
                && !value.contains("moving_piston")
                && !value.contains("bubble_column")
                && !value.equals("minecraft:light")
                && !value.equals("minecraft:fire")
                && !value.equals("minecraft:soul_fire")
                && !value.equals("minecraft:water")
                && !value.equals("minecraft:lava");
    }

    static String categoryOf(String itemId) {
        String id = itemId.toLowerCase(Locale.ROOT);
        if (id.equals("ae2:creative_energy_cell")) {
            return "ae2_processing";
        }
        if (in(id,
                "minecraft:beacon",
                "minecraft:dragon_egg",
                "minecraft:nether_star",
                "minecraft:elytra",
                "minecraft:heavy_core")) {
            return "legend";
        }
        String namespace = id.contains(":") ? id.substring(0, id.indexOf(':')) : "minecraft";
        String path = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        if (namespace.equals("ae2")
                || namespace.startsWith("ae2")
                || namespace.startsWith("aeinfinity")
                || namespace.startsWith("appliedenergistics")) {
            if (path.contains("dimension_card")
                    || path.contains("infinity_card")
                    || isAeAutomationItem(path)) {
                return "ae2_automation";
            }
            if (isAeProcessingItem(path)) {
                return "ae2_processing";
            }
            return "ae2_network";
        }
        if (namespace.startsWith("sophisticated")) {
            return "storage";
        }
        if (namespace.equals("travelersbackpack")) {
            return "storage";
        }
        if (namespace.equals("ts_multitools") || namespace.equals("tokorotenslime")) {
            return "module_tools";
        }
        if (path.endsWith("_spawn_egg")) {
            return "animals";
        }
        if (in(namespace, "simplehats", "immersive_armors")
                || path.contains("helmet")
                || path.contains("chestplate")
                || path.contains("leggings")
                || path.contains("boots")) {
            return "wardrobe";
        }
        if (namespace.equals("fantasy_weapons")
                || namespace.equals("magistuarmory")
                || path.contains("sword")
                || path.contains("battleaxe")
                || path.contains("greatsword")
                || path.contains("polearm")
                || path.contains("dagger")
                || path.contains("mace")) {
            return "weapons";
        }
        if (in(namespace, "mcwfurnitures", "another_furniture", "handcrafted", "beautify",
                "mr_crayfish_furniture")
                || containsAny(path, "chair", "table", "cabinet", "drawer", "sofa", "couch",
                "bookshelf", "wardrobe", "nightstand", "desk", "stool", "bench")) {
            return "furnishing";
        }
        if (in(namespace, "rechiseled", "mcwroofs", "mcwwindows", "mcwdoors", "mcwtrpdoors",
                "mcwfences", "decorative_blocks", "chipped")) {
            return "architecture";
        }
        if (in(namespace, "farmingforblockheads", "cnk", "cookingforblockheads",
                "pantryforblockheads", "fertilegrounds", "sereneseasons", "wilderflowers",
                "homesteads", "farm_and_charm", "farmersdelight")) {
            return "farming";
        }
        if (in(namespace, "aquaculture", "exlinefishing", "stardew_fishing")
                || containsAny(path, "fish", "cod", "salmon", "tuna", "trout", "bass", "carp",
                "eel", "shark", "mahimahi", "arapaima", "angelfish", "anchovy", "bobber")) {
            return "fish";
        }
        if (in(namespace, "villagersplus", "morevillagers", "easy_villagers", "easy_npc",
                "easy_npc_config_ui", "guardvillagers", "waystones")) {
            return "town_services";
        }
        if (in(namespace, "naturescompass", "travelerscompass", "spelunkery", "ecologics",
                "naturalist")) {
            if (path.contains("log") || path.contains("planks") || path.contains("wood")) {
                return "wood";
            }
            return "exploration";
        }
        if (path.startsWith("cooked_") || path.startsWith("fried_") || path.contains("fish_and_chips")) {
            return "prepared_food";
        }
        if (path.endsWith("_seeds") || path.equals("seeds")) {
            return "seeds";
        }
        if (path.equals("wheat")
                || path.equals("carrot")
                || path.equals("potato")
                || path.equals("beetroot")
                || path.contains("cabbage")
                || path.contains("tomato")
                || path.contains("rice")) {
            return "crops";
        }
        if (path.contains("egg")
                || path.contains("leather")
                || path.contains("wool")
                || path.contains("feather")
                || path.contains("honey")
                || path.equals("milk_bucket")) {
            return "products";
        }
        if (path.contains("coal")
                || path.contains("iron")
                || path.contains("copper")
                || path.contains("gold")
                || path.contains("diamond")
                || path.contains("redstone")
                || path.contains("lapis")
                || path.contains("quartz")
                || path.contains("amethyst")
                || path.contains("netherite")) {
            return "ores";
        }
        if (path.contains("log")
                || path.contains("planks")
                || path.contains("wood")
                || path.contains("sapling")) {
            return "wood";
        }
        if (path.contains("pickaxe")
                || path.contains("axe")
                || path.contains("shovel")
                || path.contains("hoe")) {
            return "tools";
        }
        if (path.contains("bread")
                || path.contains("stew")
                || path.contains("soup")
                || path.contains("pie")
                || path.contains("meal")
                || path.contains("apple")
                || path.contains("berry")) {
            return "food";
        }
        return "blocks";
    }

    private static boolean in(String value, String... candidates) {
        for (String candidate : candidates) {
            if (value.equals(candidate)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsAny(String value, String... needles) {
        for (String needle : needles) {
            if (value.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isAeProcessingItem(String path) {
        return path.contains("press")
                || path.contains("printed_")
                || path.endsWith("_processor")
                || path.contains("inscriber")
                || path.contains("certus")
                || path.contains("quartz")
                || path.contains("sky_stone")
                || path.contains("sky_dust")
                || path.contains("ender_dust")
                || path.contains("cable")
                || path.contains("paint_ball")
                || path.contains("anchor")
                || path.contains("crank")
                || path.contains("charger");
    }

    private static boolean isAeAutomationItem(String path) {
        return path.contains("pattern")
                || path.contains("interface")
                || path.contains("crafting")
                || path.contains("level_emitter")
                || path.contains("spatial")
                || path.contains("quantum")
                || path.contains("wireless")
                || path.contains("p2p")
                || path.contains("formation_plane")
                || path.contains("annihilation_plane")
                || path.contains("export_bus")
                || path.contains("import_bus")
                || path.contains("storage_bus");
    }

    static String stackName(String itemId) {
        Identifier id = Identifier.tryParse(itemId);
        if (id == null) {
            return itemId;
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        return item == Items.AIR ? itemId : item.getDefaultInstance().getHoverName().getString();
    }

    private static String money(double value) {
        double absolute = Math.abs(value);
        if (absolute >= 1_000_000_000_000_000.0) {
            return String.format(Locale.ROOT, "%.2fQ", value / 1_000_000_000_000_000.0);
        }
        if (absolute >= 1_000_000_000_000.0) {
            return String.format(Locale.ROOT, "%.2fT", value / 1_000_000_000_000.0);
        }
        if (absolute >= 1_000_000_000.0) {
            return String.format(Locale.ROOT, "%.2fB", value / 1_000_000_000.0);
        }
        if (absolute >= 1_000_000.0) {
            return String.format(Locale.ROOT, "%.2fM", value / 1_000_000.0);
        }
        return String.format(Locale.ROOT, "%,.2f", value);
    }

    private static double roundTwo(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private record MarketView(String category, int page, String query, TownCounter counter) {
    }

    private static PreparedTrade prepareTrade(ServerPlayer player, String itemId, int slot, int maxCount) {
        return prepareTrade(player, itemId, slot, maxCount, null);
    }

    private static PreparedTrade prepareTrade(ServerPlayer player, String itemId, int slot, int maxCount, Long ajiuDay) {
        return new PreparedTrade(itemId, slot, maxCount, marketFor(player).id,
                MarketMenu.counterFor(player) == null ? null : player.containerMenu, ajiuDay);
    }

    private static boolean matchesPreparedTrade(ServerPlayer player, PreparedTrade prepared) {
        return prepared != null && prepared.teamId().equals(marketFor(player).id)
                && (MarketMenu.counterFor(player) == null
                ? prepared.counterMenu() == null : prepared.counterMenu() == player.containerMenu);
    }

    private record PreparedTrade(String itemId, int inventorySlot, int maxCount, String teamId,
                                 net.minecraft.world.inventory.AbstractContainerMenu counterMenu, Long ajiuDay) {
    }
}



