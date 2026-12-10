package com.starsleap.townmarket;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.server.level.ServerPlayer;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class TeamCommands {
    private TeamCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        CommandNode<CommandSourceStack> root = dispatcher.getRoot().getChild("910");
        if (root == null) {
            return;
        }
        root.addChild(playerTeamRoot());
        CommandNode<CommandSourceStack> admin = root.getChild("admin");
        if (admin != null) {
            admin.addChild(adminTeamRoot());
            admin.addChild(configRoot());
            admin.addChild(Commands.literal("unlockrules")
                    .requires(TeamCommands::isAdministrator)
                    .then(Commands.literal("reload").executes(context ->
                            TownMarketMod.reloadUnlockRules(context.getSource())
                    ))
                    .build());
        }
    }

    private static CommandNode<CommandSourceStack> playerTeamRoot() {
        return Commands.literal("team")
                .executes(context -> showTeam(context.getSource().getPlayerOrException()))
                .then(Commands.literal("create")
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .executes(context -> createTeam(
                                        context.getSource().getPlayerOrException(),
                                        StringArgumentType.getString(context, "name")
                                ))))
                .then(Commands.literal("invite")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> invite(
                                        context.getSource().getPlayerOrException(),
                                        EntityArgument.getPlayer(context, "player")
                                ))))
                .then(Commands.literal("accept").executes(context -> accept(
                        context.getSource().getPlayerOrException()
                )))
                .then(Commands.literal("decline").executes(context -> decline(
                        context.getSource().getPlayerOrException()
                )))
                .then(Commands.literal("join-public")
                        .then(Commands.argument("team", StringArgumentType.word())
                                .executes(context -> joinPublic(
                                        context.getSource().getPlayerOrException(),
                                        StringArgumentType.getString(context, "team")
                                ))))
                .then(Commands.literal("info").executes(context -> showTeam(
                        context.getSource().getPlayerOrException()
                )))
                .then(Commands.literal("members").executes(context -> showMembers(
                        context.getSource().getPlayerOrException(),
                        TownMarketMod.marketFor(context.getSource().getPlayerOrException())
                )))
                .then(Commands.literal("book")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> giveTeamBook(
                                        context.getSource().getPlayerOrException(),
                                        EntityArgument.getPlayer(context, "player")
                                ))))
                .then(Commands.literal("kick")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> kick(
                                        context.getSource().getPlayerOrException(),
                                        EntityArgument.getPlayer(context, "player")
                                ))))
                .then(Commands.literal("promote")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> setRole(
                                        context.getSource().getPlayerOrException(),
                                        EntityArgument.getPlayer(context, "player"),
                                        MarketState.ADMIN
                                ))))
                .then(Commands.literal("demote")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> setRole(
                                        context.getSource().getPlayerOrException(),
                                        EntityArgument.getPlayer(context, "player"),
                                        MarketState.MEMBER
                                ))))
                .then(Commands.literal("transfer")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> transfer(
                                        context.getSource().getPlayerOrException(),
                                        EntityArgument.getPlayer(context, "player")
                                ))))
                .then(Commands.literal("rename")
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .executes(context -> rename(
                                        context.getSource().getPlayerOrException(),
                                        StringArgumentType.getString(context, "name")
                                ))))
                .then(Commands.literal("leave").executes(context -> leave(
                        context.getSource().getPlayerOrException()
                )))
                .then(Commands.literal("disband")
                        .then(Commands.literal("confirm").executes(context -> disband(
                                context.getSource().getPlayerOrException()
                        ))))
                .build();
    }

    private static CommandNode<CommandSourceStack> adminTeamRoot() {
        return Commands.literal("team")
                .requires(TeamCommands::isAdministrator)
                .executes(context -> adminList(context.getSource()))
                .then(Commands.literal("list").executes(context -> adminList(context.getSource())))
                .then(Commands.literal("info")
                        .then(Commands.argument("team", StringArgumentType.word())
                                .executes(context -> adminInfo(
                                        context.getSource(),
                                        StringArgumentType.getString(context, "team")
                                ))))
                .then(Commands.literal("add")
                        .then(Commands.argument("team", StringArgumentType.word())
                                .then(Commands.argument("players", EntityArgument.players())
                                        .executes(context -> adminAdd(
                                                context.getSource(),
                                                StringArgumentType.getString(context, "team"),
                                                EntityArgument.getPlayers(context, "players")
                                        )))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("team", StringArgumentType.word())
                                .then(Commands.argument("players", EntityArgument.players())
                                        .executes(context -> adminRemove(
                                                context.getSource(),
                                                StringArgumentType.getString(context, "team"),
                                                EntityArgument.getPlayers(context, "players")
                                        )))))
                .then(Commands.literal("role")
                        .then(Commands.argument("team", StringArgumentType.word())
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("role", StringArgumentType.word())
                                                .executes(context -> adminRole(
                                                        context.getSource(),
                                                        StringArgumentType.getString(context, "team"),
                                                        EntityArgument.getPlayer(context, "player"),
                                                        StringArgumentType.getString(context, "role")
                                                ))))))
                .then(Commands.literal("book")
                        .then(Commands.argument("team", StringArgumentType.word())
                                .then(Commands.argument("players", EntityArgument.players())
                                        .executes(context -> adminBook(
                                                context.getSource(),
                                                StringArgumentType.getString(context, "team"),
                                                EntityArgument.getPlayers(context, "players")
                                        )))))
                .then(Commands.literal("balance")
                        .then(Commands.argument("team", StringArgumentType.word())
                                .then(Commands.literal("get").executes(context -> adminBalance(
                                        context.getSource(),
                                        StringArgumentType.getString(context, "team"),
                                        "get",
                                        0.0
                                )))
                                .then(Commands.literal("set")
                                        .then(Commands.argument(
                                                "amount",
                                                DoubleArgumentType.doubleArg(
                                                        0.0,
                                                        MarketState.MAX_BALANCE
                                                )
                                        )
                                                .executes(context -> adminBalance(
                                                        context.getSource(),
                                                        StringArgumentType.getString(context, "team"),
                                                        "set",
                                                        DoubleArgumentType.getDouble(context, "amount")
                                                ))))
                                .then(Commands.literal("add")
                                        .then(Commands.argument(
                                                "amount",
                                                DoubleArgumentType.doubleArg(
                                                        -MarketState.MAX_BALANCE,
                                                        MarketState.MAX_BALANCE
                                                )
                                        ).executes(context -> adminBalance(
                                                context.getSource(),
                                                StringArgumentType.getString(context, "team"),
                                                "add",
                                                DoubleArgumentType.getDouble(context, "amount")
                                        ))))))
                .then(Commands.literal("unlock")
                        .then(Commands.argument("team", StringArgumentType.word())
                                .then(Commands.argument("channel", StringArgumentType.word())
                                        .suggests((context, builder) -> {
                                            for (String channel : TownMarketMod.allChannels()) {
                                                builder.suggest(channel);
                                            }
                                            builder.suggest("all");
                                            return builder.buildFuture();
                                        })
                                        .executes(context -> adminChannel(
                                                context.getSource(),
                                                StringArgumentType.getString(context, "team"),
                                                StringArgumentType.getString(context, "channel"),
                                                true
                                        )))))
                .then(Commands.literal("relock")
                        .then(Commands.argument("team", StringArgumentType.word())
                                .then(Commands.argument("channel", StringArgumentType.word())
                                        .executes(context -> adminChannel(
                                                context.getSource(),
                                                StringArgumentType.getString(context, "team"),
                                                StringArgumentType.getString(context, "channel"),
                                                false
                                        )))))
                .then(Commands.literal("resetprices")
                        .then(Commands.argument("team", StringArgumentType.word())
                                .executes(context -> adminResetPrices(
                                        context.getSource(),
                                        StringArgumentType.getString(context, "team")
                                ))))
                .then(Commands.literal("unlockrules")
                        .then(Commands.literal("reload").executes(context ->
                                TownMarketMod.reloadUnlockRules(context.getSource())
                        )))
                .then(Commands.literal("disband")
                        .then(Commands.argument("team", StringArgumentType.word())
                                .then(Commands.literal("confirm").executes(context -> adminDisband(
                                        context.getSource(),
                                        StringArgumentType.getString(context, "team")
                                )))))
                .build();
    }

    private static CommandNode<CommandSourceStack> configRoot() {
        return Commands.literal("config")
                .requires(TeamCommands::isAdministrator)
                .executes(context -> listConfigPacks(context.getSource()))
                .then(Commands.literal("list").executes(context ->
                        listConfigPacks(context.getSource())
                ))
                .then(Commands.literal("path").executes(context -> {
                    context.getSource().sendSuccess(
                            () -> Component.literal(
                                    "910 配置目录：" + TownMarketMod.configDirectory()
                            ),
                            false
                    );
                    return 1;
                }))
                .then(Commands.literal("reload").executes(context ->
                        TownMarketMod.reloadUnlockRules(context.getSource())
                ))
                .then(Commands.literal("enable")
                        .then(Commands.argument("pack", StringArgumentType.word())
                                .suggests((context, builder) -> {
                                    for (String name : ConfigPacks.names(TownMarketMod.configDirectory())) {
                                        builder.suggest(name);
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(context -> setConfigPack(
                                        context.getSource(),
                                        StringArgumentType.getString(context, "pack"),
                                        true
                                ))))
                .then(Commands.literal("disable")
                        .then(Commands.argument("pack", StringArgumentType.word())
                                .suggests((context, builder) -> {
                                    for (String name : ConfigPacks.names(TownMarketMod.configDirectory())) {
                                        builder.suggest(name);
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(context -> setConfigPack(
                                        context.getSource(),
                                        StringArgumentType.getString(context, "pack"),
                                        false
                                ))))
                .build();
    }

    private static int listConfigPacks(CommandSourceStack source) {
        source.sendSuccess(
                () -> Component.literal("910 动态配置 · " + TownMarketMod.configDirectory()),
                false
        );
        for (var file : ConfigPacks.files(TownMarketMod.configDirectory())) {
            source.sendSuccess(() -> Component.literal("• " + ConfigPacks.summary(file)), false);
        }
        source.sendSuccess(
                () -> Component.literal(
                        "操作：/910 admin config enable|disable <配置包> · reload"
                ),
                false
        );
        return 1;
    }

    private static int setConfigPack(
            CommandSourceStack source,
            String reference,
            boolean enabled
    ) {
        if (!ConfigPacks.setEnabled(TownMarketMod.configDirectory(), reference, enabled)) {
            source.sendFailure(Component.literal("找不到或无法修改配置包：" + reference));
            return 0;
        }
        TownMarketMod.reloadUnlockRules(source);
        source.sendSuccess(
                () -> Component.literal(
                        "配置包 " + reference + " 已" + (enabled ? "启用" : "停用") + "并重载。"
                ),
                true
        );
        return 1;
    }

    static int createTeam(ServerPlayer player, String name) {
        if (!TownVisits.requireRegistration(player)) return 0;
        if (!validTeamName(name)) {
            fail(player, "团队名需为 2-16 个汉字、字母、数字、下划线或短横线。");
            return 0;
        }
        TeamStore store = TownMarketMod.teamStore();
        MarketState current = TownMarketMod.marketFor(player);
        if (!current.id.equals(TeamStore.DEFAULT_TEAM_ID)) {
            fail(player, "你已经属于团队“" + current.name + "”。请先退出或处理现有团队。");
            return 0;
        }
        if (store.nameExists(name, null)) {
            fail(player, "团队名“" + name + "”已经被使用。");
            return 0;
        }
        MarketState team = store.createTeam(player.getUUID(), name);
        team.memberNames.put(player.getUUID().toString(), player.getGameProfile().name());
        TownMarketMod.saveTeamData();
        player.sendSystemMessage(Component.literal(
                "团队“" + team.name + "”创建成功。你是创始人，可以邀请朋友、任命管理员和发放市场终端。"
        ).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        player.closeContainer();
        if (TownMarketMod.hasMarketTerminal(player)) {
            TownMarketMod.runNextTick(player, () -> TownMarketMod.openTerminal(player));
        }
        return 1;
    }

    private static int invite(ServerPlayer player, ServerPlayer target) {
        MarketState team = TownMarketMod.marketFor(player);
        if (!requireTeamRecruiter(player, team)) {
            return 0;
        }
        if (team.isMember(target.getUUID().toString())) {
            fail(player, "对方已经在你的团队中。");
            return 0;
        }
        if (team.memberRoles.size() >= TeamStore.MAX_TEAM_MEMBERS) {
            fail(player, "团队人数已满（最多 " + TeamStore.MAX_TEAM_MEMBERS + " 人）。");
            return 0;
        }
        TeamStore store = TownMarketMod.teamStore();
        store.pendingInvites.put(target.getUUID().toString(), team.id);
        team.memberNames.put(target.getUUID().toString(), target.getGameProfile().name());
        TownMarketMod.saveTeamData();
        target.sendSystemMessage(Component.literal(
                player.getGameProfile().name() + " 邀请你加入团队“" + team.name
                        + "”。输入 /910 team accept 加入，或 /910 team decline 拒绝。"
        ).withStyle(ChatFormatting.GOLD));
        player.sendSystemMessage(Component.literal("邀请已发送。团队余额和渠道只对成员共享。")
                .withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static int accept(ServerPlayer player) {
        if (!TownVisits.requireRegistration(player)) return 0;
        TeamStore store = TownMarketMod.teamStore();
        String teamId = store.pendingInvites.get(player.getUUID().toString());
        MarketState team = teamId == null ? null : store.teams.get(teamId);
        if (team == null) {
            fail(player, "没有待处理的团队邀请。");
            return 0;
        }
        MarketState current = TownMarketMod.marketFor(player);
        if (!current.id.equals(TeamStore.DEFAULT_TEAM_ID)
                && current.isFounder(player.getUUID().toString())) {
            fail(player, "你是当前团队创始人，请先转移创始人身份再转入其他团队。");
            return 0;
        }
        if (!store.joinTeam(player.getUUID(), team)) {
            fail(player, "团队人数已满（最多 " + TeamStore.MAX_TEAM_MEMBERS + " 人）。");
            return 0;
        }
        team.memberNames.put(player.getUUID().toString(), player.getGameProfile().name());
        TownMarketMod.saveTeamData();
        player.sendSystemMessage(Component.literal(
                "已加入团队“" + team.name + "”，身份：成员。"
        ).withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static int decline(ServerPlayer player) {
        String removed = TownMarketMod.teamStore().pendingInvites.remove(player.getUUID().toString());
        if (removed == null) {
            fail(player, "没有待处理的团队邀请。");
            return 0;
        }
        TownMarketMod.saveTeamData();
        player.sendSystemMessage(Component.literal("已拒绝团队邀请。")
                .withStyle(ChatFormatting.GRAY));
        return 1;
    }

    private static int joinPublic(ServerPlayer player, String teamId) {
        if (!TownVisits.requireRegistration(player)) return 0;
        TeamStore store = TownMarketMod.teamStore();
        MarketState target = store.teams.get(teamId);
        if (target == null || target.id.equals(TeamStore.DEFAULT_TEAM_ID)) {
            fail(player, "这个团队不存在或不能直接加入。");
            return 0;
        }
        MarketState current = TownMarketMod.marketFor(player);
        if (!current.id.equals(TeamStore.DEFAULT_TEAM_ID)) {
            fail(player, "你已经属于团队“" + current.name + "”，不能直接切换。");
            return 0;
        }
        if (!store.joinTeam(player.getUUID(), target)) {
            fail(player, "团队人数已满（最多 " + TeamStore.MAX_TEAM_MEMBERS + " 人）。");
            return 0;
        }
        target.memberNames.put(player.getUUID().toString(), player.getGameProfile().name());
        TownMarketMod.saveTeamData();
        player.sendSystemMessage(Component.literal(
                "已加入团队“" + target.name + "”，身份：成员。"
        ).withStyle(ChatFormatting.GREEN));
        player.closeContainer();
        TownMarketMod.runNextTick(player, () -> TeamManageMenu.open(player));
        return 1;
    }

    private static int giveTeamBook(ServerPlayer player, ServerPlayer target) {
        if (TownMarketMod.procurementEnabled()) {
            fail(player, "采购前瞻的终端需由符合资格的团队成员到阿玖工作台组装。");
            return 0;
        }
        MarketState team = TownMarketMod.marketFor(player);
        if (!requireTeamRecruiter(player, team)) {
            return 0;
        }
        if (!team.isMember(target.getUUID().toString())) {
            fail(player, "只能给本团队成员发放 910菜市场终端。");
            return 0;
        }
        TownMarketMod.grantMarketBook(target);
        player.sendSystemMessage(Component.literal(
                "已为 " + target.getGameProfile().name() + " 发放“" + team.name + "”的 910菜市场终端。"
        ).withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static int kick(ServerPlayer player, ServerPlayer target) {
        MarketState team = TownMarketMod.marketFor(player);
        if (!requireTeamManager(player, team)) {
            return 0;
        }
        String targetId = target.getUUID().toString();
        String targetRole = team.roleOf(targetId);
        if (targetRole.isBlank()) {
            fail(player, "对方不是本团队成员。");
            return 0;
        }
        if (MarketState.FOUNDER.equals(targetRole)) {
            fail(player, "创始人不能被踢出，请先转移创始人身份或解散团队。");
            return 0;
        }
        if (MarketState.ADMIN.equals(targetRole) && !team.isFounder(player.getUUID().toString())) {
            fail(player, "只有创始人可以移除团队管理员。");
            return 0;
        }
        TeamStore store = TownMarketMod.teamStore();
        store.leaveCurrentTeam(target.getUUID());
        store.assignDefault(target.getUUID());
        team.memberNames.remove(targetId);
        TownMarketMod.saveTeamData();
        target.sendSystemMessage(Component.literal(
                "你已被移出团队“" + team.name
                        + "”，市场权限和黑市贡献已重置，当前回到默认小镇。"
        ).withStyle(ChatFormatting.YELLOW));
        player.sendSystemMessage(Component.literal("已将 " + target.getGameProfile().name() + " 移出团队。")
                .withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static int setRole(ServerPlayer player, ServerPlayer target, String role) {
        MarketState team = TownMarketMod.marketFor(player);
        if (!team.isFounder(player.getUUID().toString())) {
            fail(player, "只有创始人可以任命或撤销团队管理员。");
            return 0;
        }
        String targetId = target.getUUID().toString();
        if (!team.isMember(targetId) || team.isFounder(targetId)) {
            fail(player, "只能调整普通成员或管理员；创始人身份请用 /910 team transfer。");
            return 0;
        }
        team.memberRoles.put(targetId, role);
        team.memberNames.put(targetId, target.getGameProfile().name());
        TownMarketMod.saveTeamData();
        target.sendSystemMessage(Component.literal(
                "你在团队“" + team.name + "”中的身份已变为："
                        + TownMarketMod.roleDisplayName(role)
        ).withStyle(ChatFormatting.GOLD));
        return 1;
    }

    private static int transfer(ServerPlayer player, ServerPlayer target) {
        MarketState team = TownMarketMod.marketFor(player);
        if (!team.isFounder(player.getUUID().toString())) {
            fail(player, "只有创始人可以转移团队。");
            return 0;
        }
        String targetId = target.getUUID().toString();
        if (!team.isMember(targetId) || target.getUUID().equals(player.getUUID())) {
            fail(player, "请选择另一名现有团队成员。");
            return 0;
        }
        team.memberRoles.put(player.getUUID().toString(), MarketState.ADMIN);
        team.memberRoles.put(targetId, MarketState.FOUNDER);
        team.founder = targetId;
        team.memberNames.put(targetId, target.getGameProfile().name());
        TownMarketMod.saveTeamData();
        target.sendSystemMessage(Component.literal("你已成为团队“" + team.name + "”的创始人。")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        player.sendSystemMessage(Component.literal("创始人身份已转交给 " + target.getGameProfile().name() + "。")
                .withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static int rename(ServerPlayer player, String name) {
        MarketState team = TownMarketMod.marketFor(player);
        if (!team.isFounder(player.getUUID().toString())) {
            fail(player, "只有创始人可以修改团队名。");
            return 0;
        }
        if (!validTeamName(name)) {
            fail(player, "团队名需为 2-16 个汉字、字母、数字、下划线或短横线。");
            return 0;
        }
        if (TownMarketMod.teamStore().nameExists(name, team.id)) {
            fail(player, "团队名“" + name + "”已经被使用。");
            return 0;
        }
        String old = team.name;
        team.name = name;
        TownMarketMod.saveTeamData();
        player.sendSystemMessage(Component.literal("团队已从“" + old + "”改名为“" + name + "”。")
                .withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static int leave(ServerPlayer player) {
        MarketState team = TownMarketMod.marketFor(player);
        if (team.id.equals(TeamStore.DEFAULT_TEAM_ID)) {
            fail(player, "你已经在默认小镇，可以直接创建自己的团队。");
            return 0;
        }
        if (team.isFounder(player.getUUID().toString())) {
            fail(player, "创始人不能直接退出，请先 /910 team transfer 或 /910 team disband confirm。");
            return 0;
        }
        TeamStore store = TownMarketMod.teamStore();
        store.leaveCurrentTeam(player.getUUID());
        store.assignDefault(player.getUUID());
        team.memberNames.remove(player.getUUID().toString());
        TownMarketMod.saveTeamData();
        player.sendSystemMessage(Component.literal(
                        "已退出团队“" + team.name
                                + "”，市场权限和黑市贡献已重置，回到默认小镇。"
                )
                .withStyle(ChatFormatting.YELLOW));
        return 1;
    }

    private static int disband(ServerPlayer player) {
        MarketState team = TownMarketMod.marketFor(player);
        if (team.id.equals(TeamStore.DEFAULT_TEAM_ID)) {
            fail(player, "默认小镇不能由玩家解散。");
            return 0;
        }
        if (!team.isFounder(player.getUUID().toString())) {
            fail(player, "只有创始人可以解散团队。");
            return 0;
        }
        disbandTeam(team);
        player.sendSystemMessage(Component.literal("团队“" + team.name + "”已解散。")
                .withStyle(ChatFormatting.YELLOW));
        return 1;
    }

    private static int showTeam(ServerPlayer player) {
        MarketState team = TownMarketMod.marketFor(player);
        player.sendSystemMessage(Component.literal(
                "════ " + teamLabel(team) + " ════"
        ).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        player.sendSystemMessage(Component.literal(
                "身份：" + TownMarketMod.roleDisplayName(team.roleOf(player.getUUID().toString()))
                        + " · 成员 " + team.memberRoles.size()
                        + " · 共享余额 " + String.format(Locale.ROOT, "%.2f", team.balance)
        ).withStyle(ChatFormatting.GREEN));
        String invite = TownMarketMod.teamStore().pendingInvites.get(player.getUUID().toString());
        if (invite != null && TownMarketMod.teamStore().teams.containsKey(invite)) {
            player.sendSystemMessage(Component.literal(
                    "待处理邀请：" + TownMarketMod.teamStore().teams.get(invite).name
                            + "，输入 /910 team accept"
            ).withStyle(ChatFormatting.AQUA));
        }
        if (team.canManage(player.getUUID().toString())) {
            player.sendSystemMessage(Component.literal(
                    "管理：/910 team invite · /910 team book · /910 team kick"
            ).withStyle(ChatFormatting.GRAY));
        }
        return 1;
    }

    private static int showMembers(ServerPlayer player, MarketState team) {
        player.sendSystemMessage(Component.literal("团队成员：" + team.name)
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        team.memberRoles.entrySet().stream()
                .sorted(Comparator.comparingInt(entry -> roleOrder(entry.getValue())))
                .forEach(entry -> player.sendSystemMessage(Component.literal(
                        "• " + memberName(team, entry.getKey())
                                + " · " + TownMarketMod.roleDisplayName(entry.getValue())
                ).withStyle(ChatFormatting.WHITE)));
        return 1;
    }

    private static int adminList(CommandSourceStack source) {
        List<MarketState> teams = TownMarketMod.teamStore().sortedTeams();
        source.sendSuccess(
                () -> Component.literal("910 团队总数：" + teams.size()),
                false
        );
        for (MarketState team : teams) {
            source.sendSuccess(
                    () -> Component.literal(
                            "• " + teamLabel(team)
                                    + " · " + team.memberRoles.size() + " 人"
                                    + " · 余额 " + String.format(Locale.ROOT, "%.2f", team.balance)
                    ),
                    false
            );
        }
        return 1;
    }

    private static int adminInfo(CommandSourceStack source, String reference) {
        MarketState team = TownMarketMod.teamStore().findTeam(reference);
        if (team == null) {
            source.sendFailure(Component.literal("找不到团队：" + reference));
            return 0;
        }
        source.sendSuccess(
                () -> Component.literal(
                        "团队：" + teamLabel(team) + "\n"
                                + "ID：" + team.id + "\n"
                                + "成员：" + team.memberRoles.size() + "\n"
                                + "共享余额：" + String.format(Locale.ROOT, "%.2f", team.balance) + "\n"
                                + "待送达订单：" + team.orders.size() + "\n"
                                + "解锁渠道：" + String.join(
                                        "、",
                                        team.unlockedChannels.stream()
                                                .map(TownMarketMod::displayChannelName)
                                                .toList()
                                )
                ),
                false
        );
        return 1;
    }

    private static int adminAdd(
            CommandSourceStack source,
            String reference,
            Iterable<ServerPlayer> players
    ) {
        MarketState team = TownMarketMod.teamStore().findTeam(reference);
        if (team == null) {
            source.sendFailure(Component.literal("找不到团队：" + reference));
            return 0;
        }
        int count = 0;
        for (ServerPlayer target : players) {
            if (team.isMember(target.getUUID().toString())) {
                continue;
            }
            if (team.memberRoles.size() >= TeamStore.MAX_TEAM_MEMBERS) {
                source.sendFailure(Component.literal(
                        "团队“" + team.name + "”人数已满（最多 "
                                + TeamStore.MAX_TEAM_MEMBERS + " 人）。"
                ));
                continue;
            }
            MarketState current = TownMarketMod.marketFor(target);
            if (current.isFounder(target.getUUID().toString())) {
                source.sendFailure(Component.literal(
                        target.getGameProfile().name() + " 是团队“" + current.name + "”的创始人，不能直接移入其他团队。"
                ));
                continue;
            }
            if (!TownMarketMod.teamStore().joinTeam(target.getUUID(), team)) {
                source.sendFailure(Component.literal(
                        "团队“" + team.name + "”人数已满（最多 "
                                + TeamStore.MAX_TEAM_MEMBERS + " 人）。"
                ));
                continue;
            }
            team.memberNames.put(target.getUUID().toString(), target.getGameProfile().name());
            count++;
        }
        TownMarketMod.saveTeamData();
        int added = count;
        source.sendSuccess(
                () -> Component.literal("已将 " + added + " 名玩家加入团队“" + team.name + "”。"),
                true
        );
        return count > 0 ? 1 : 0;
    }

    private static int adminRemove(
            CommandSourceStack source,
            String reference,
            Iterable<ServerPlayer> players
    ) {
        MarketState team = TownMarketMod.teamStore().findTeam(reference);
        if (team == null) {
            source.sendFailure(Component.literal("找不到团队：" + reference));
            return 0;
        }
        int count = 0;
        for (ServerPlayer target : players) {
            String id = target.getUUID().toString();
            if (!team.isMember(id)) {
                continue;
            }
            if (team.isFounder(id)) {
                source.sendFailure(Component.literal(
                        target.getGameProfile().name() + " 是创始人，请先转移创始人身份。"
                ));
                continue;
            }
            TownMarketMod.teamStore().leaveCurrentTeam(target.getUUID());
            TownMarketMod.teamStore().assignDefault(target.getUUID());
            team.memberNames.remove(id);
            count++;
        }
        TownMarketMod.saveTeamData();
        int removed = count;
        source.sendSuccess(
                () -> Component.literal("已将 " + removed + " 名玩家移回默认小镇。"),
                true
        );
        return count > 0 ? 1 : 0;
    }

    private static int adminRole(
            CommandSourceStack source,
            String reference,
            ServerPlayer target,
            String role
    ) {
        MarketState team = TownMarketMod.teamStore().findTeam(reference);
        if (team == null) {
            source.sendFailure(Component.literal("找不到团队：" + reference));
            return 0;
        }
        String normalized = role.toLowerCase(Locale.ROOT);
        if (!normalized.equals(MarketState.MEMBER)
                && !normalized.equals(MarketState.ADMIN)
                && !normalized.equals(MarketState.FOUNDER)) {
            source.sendFailure(Component.literal("角色只能是 member、admin 或 founder。"));
            return 0;
        }
        if (team.isFounder(target.getUUID().toString())
                && !normalized.equals(MarketState.FOUNDER)) {
            source.sendFailure(Component.literal(
                    "不能直接降级当前创始人，请先把另一名成员设为 founder。"
            ));
            return 0;
        }
        if (!team.isMember(target.getUUID().toString())) {
            source.sendFailure(Component.literal("目标玩家不在这个团队。"));
            return 0;
        }
        if (normalized.equals(MarketState.FOUNDER)) {
            String oldFounder = team.founder;
            if (team.memberRoles.containsKey(oldFounder) && !oldFounder.equals(target.getUUID().toString())) {
                team.memberRoles.put(oldFounder, MarketState.ADMIN);
            }
            team.founder = target.getUUID().toString();
        }
        team.memberRoles.put(target.getUUID().toString(), normalized);
        team.memberNames.put(target.getUUID().toString(), target.getGameProfile().name());
        TownMarketMod.saveTeamData();
        source.sendSuccess(
                () -> Component.literal(
                        target.getGameProfile().name() + " 在团队“" + team.name + "”中的角色已设为 "
                                + TownMarketMod.roleDisplayName(normalized)
                ),
                true
        );
        return 1;
    }

    private static int adminBook(
            CommandSourceStack source,
            String reference,
            Iterable<ServerPlayer> players
    ) {
        if (TownMarketMod.procurementEnabled()) {
            source.sendFailure(Component.literal("采购前瞻请通过 /910 admin access grant 恢复被暂停的访问权。"));
            return 0;
        }
        MarketState team = TownMarketMod.teamStore().findTeam(reference);
        if (team == null) {
            source.sendFailure(Component.literal("找不到团队：" + reference));
            return 0;
        }
        int count = 0;
        for (ServerPlayer target : players) {
            if (!team.isMember(target.getUUID().toString())) {
                continue;
            }
            TownMarketMod.grantMarketBook(target);
            count++;
        }
        int granted = count;
        source.sendSuccess(
                () -> Component.literal("已为团队“" + team.name + "”的 " + granted + " 名玩家发放 910菜市场终端。"),
                true
        );
        return count > 0 ? 1 : 0;
    }

    static int adminBalance(
            CommandSourceStack source,
            String reference,
            String operation,
            double amount
    ) {
        MarketState team = TownMarketMod.teamStore().findTeam(reference);
        if (team == null) {
            source.sendFailure(Component.literal("找不到团队：" + reference));
            return 0;
        }
        if (operation.equals("set")) {
            team.setBalance(amount);
        } else if (operation.equals("add")) {
            team.addBalance(amount);
        }
        if (!operation.equals("get")) {
            TownMarketMod.saveTeamData();
        }
        source.sendSuccess(
                () -> Component.literal(
                        "团队“" + team.name + "”余额："
                                + TownMarketMod.formatMoney(team.balance)
                ),
                operation.equals("set") || operation.equals("add")
        );
        return 1;
    }

    private static int adminChannel(
            CommandSourceStack source,
            String reference,
            String requestedChannel,
            boolean unlock
    ) {
        MarketState team = TownMarketMod.teamStore().findTeam(reference);
        if (team == null) {
            source.sendFailure(Component.literal("找不到团队：" + reference));
            return 0;
        }
        String channel = TownMarketMod.resolveChannel(requestedChannel);
        if (channel.isBlank()) {
            source.sendFailure(Component.literal("未知渠道：" + requestedChannel));
            return 0;
        }
        if (!unlock && channel.equals("basic")) {
            source.sendFailure(Component.literal("basic 渠道不能撤销。"));
            return 0;
        }
        if (unlock && channel.equals("all")) {
            team.unlockedChannels.addAll(TownMarketMod.allChannels());
            team.manuallyLockedChannels.clear();
        } else if (unlock) {
            team.unlockedChannels.add(channel);
            team.manuallyLockedChannels.remove(channel);
        } else if (channel.equals("all")) {
            team.unlockedChannels.clear();
            team.unlockedChannels.add("basic");
            team.manuallyLockedChannels.addAll(TownMarketMod.allChannels());
            team.manuallyLockedChannels.remove("basic");
        } else if (!channel.equals("basic")) {
            team.unlockedChannels.remove(channel);
            team.manuallyLockedChannels.add(channel);
        }
        TownMarketMod.saveTeamData();
        source.sendSuccess(
                () -> Component.literal(
                        (unlock ? "已为团队“" : "已从团队“") + team.name
                                + (unlock ? "”解锁：" : "”撤销：")
                                + TownMarketMod.displayChannelName(channel)
                ),
                true
        );
        return 1;
    }

    private static int adminResetPrices(CommandSourceStack source, String reference) {
        MarketState team = TownMarketMod.teamStore().findTeam(reference);
        if (team == null) {
            source.sendFailure(Component.literal("找不到团队：" + reference));
            return 0;
        }
        team.resetPrices();
        TownMarketMod.saveTeamData();
        source.sendSuccess(
                () -> Component.literal("团队“" + team.name + "”的市场价格和分类指数已恢复基线。"),
                true
        );
        return 1;
    }

    private static int adminDisband(CommandSourceStack source, String reference) {
        MarketState team = TownMarketMod.teamStore().findTeam(reference);
        if (team == null) {
            source.sendFailure(Component.literal("找不到团队：" + reference));
            return 0;
        }
        if (team.id.equals(TeamStore.DEFAULT_TEAM_ID)) {
            source.sendFailure(Component.literal("默认小镇不能被删除。"));
            return 0;
        }
        String name = team.name;
        disbandTeam(team);
        source.sendSuccess(() -> Component.literal("团队“" + name + "”已强制解散。"), true);
        return 1;
    }

    private static void disbandTeam(MarketState team) {
        TeamStore store = TownMarketMod.teamStore();
        MarketState defaults = store.defaultTeam();
        for (String playerId : List.copyOf(team.memberRoles.keySet())) {
            try {
                store.clearTeamBoundPlayerState(UUID.fromString(playerId));
            } catch (IllegalArgumentException ignored) {
                // Legacy non-UUID member records are still removed below.
            }
            store.playerTeams.remove(playerId);
            defaults.memberRoles.put(playerId, MarketState.MEMBER);
            defaults.memberNames.put(playerId, team.memberNames.getOrDefault(playerId, playerId));
        }
        store.pendingInvites.entrySet().removeIf(entry -> entry.getValue().equals(team.id));
        store.teams.remove(team.id);
        TownMarketMod.saveTeamData();
    }

    private static boolean requireTeamManager(ServerPlayer player, MarketState team) {
        if (team.id.equals(TeamStore.DEFAULT_TEAM_ID)) {
            fail(player, "默认小镇没有玩家管理权限；请先创建自己的团队，或联系服务器 OP。");
            return false;
        }
        if (!team.canManage(player.getUUID().toString())) {
            fail(player, "只有团队创始人或管理员可以执行这个操作。");
            return false;
        }
        return true;
    }

    private static boolean requireTeamRecruiter(ServerPlayer player, MarketState team) {
        if (team.id.equals(TeamStore.DEFAULT_TEAM_ID)) {
            fail(player, "请先创建或加入一个 910 团队。");
            return false;
        }
        if (!team.isMember(player.getUUID().toString())) {
            fail(player, "你不属于这个团队。");
            return false;
        }
        if (!hasGuideOrMarketAccess(player)) {
            fail(player, "需要持有 910 菜市场指南或有效的市场权限，才能邀请、发放终端。");
            return false;
        }
        return true;
    }

    static boolean hasGuideOrMarketAccess(ServerPlayer player) {
        boolean terminalAccess = TownMarketMod.procurementEnabled()
                ? ProcurementService.canAssemble(player) && ProcurementService.hasTerminal(player)
                : TownMarketMod.teamStore().isAuthorized(player.getUUID()) && TownMarketMod.hasMarketTerminal(player);
        if (terminalAccess) {
            return true;
        }
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).is(ModItems.GUIDE_BOOK.get())) {
                return true;
            }
        }
        return false;
    }

    private static boolean isAdministrator(CommandSourceStack source) {
        return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    private static void fail(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.literal(message).withStyle(ChatFormatting.RED));
    }

    static boolean validTeamName(String name) {
        return name != null && name.matches("[\\p{L}\\p{N}_-]{2,16}");
    }

    private static String memberName(MarketState team, String playerId) {
        String name = team.memberNames.get(playerId);
        return name == null || name.isBlank() ? playerId.substring(0, 8) : name;
    }

    private static String teamLabel(MarketState team) {
        return team.name + " (" + team.id + ")";
    }

    private static int roleOrder(String role) {
        return switch (role) {
            case MarketState.FOUNDER -> 0;
            case MarketState.ADMIN -> 1;
            default -> 2;
        };
    }

    private static double roundTwo(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}

