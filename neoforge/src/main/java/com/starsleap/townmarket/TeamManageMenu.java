package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;
import java.util.Locale;
import java.util.Comparator;

public final class TeamManageMenu extends TownMarketMenu {
    private TeamManageMenu(int id, Inventory inventory, SimpleContainer container) {
        super(id, inventory, container);
    }

    public static void open(ServerPlayer player) {
        SimpleContainer container = new SimpleContainer(54);
        MarketState team = TownMarketMod.marketState(player);
        ItemStack card = new ItemStack(Items.NAME_TAG);
        card.set(DataComponents.CUSTOM_NAME,
                Component.literal("团队：" + team.name)
                        .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        card.set(DataComponents.LORE, new ItemLore(List.of(
                line("共享余额：" + TownMarketMod.formatMoney(team.balance)),
                line("团队编号：" + team.id),
                line("成员：" + team.memberRoles.size() + "/" + TeamStore.MAX_TEAM_MEMBERS),
                line("你的身份：" + TownMarketMod.roleDisplayName(
                        team.roleOf(player.getUUID().toString())
                )),
                line("可管理=" + team.canManage(player.getUUID().toString())),
                line("可招募=" + (
                        !team.id.equals(TeamStore.DEFAULT_TEAM_ID)
                                && TeamCommands.hasGuideOrMarketAccess(player)
                )),
                line("team_id=" + team.id)
        )));
        container.setItem(0, card);

        int playerSlot = 1;
        boolean canManage = team.canManage(player.getUUID().toString());
        boolean playersTruncated = false;
        for (ServerPlayer online : player.level().getServer().getPlayerList().getPlayers()) {
            if (online == player) {
                continue;
            }
            if (playerSlot > 27) {
                playersTruncated = true;
                break;
            }
            MarketState onlineTeam = TownMarketMod.marketFor(online);
            ItemStack head = new ItemStack(Items.PLAYER_HEAD);
            head.set(DataComponents.CUSTOM_NAME, Component.literal(online.getGameProfile().name())
                    .withStyle(ChatFormatting.WHITE));
            head.set(DataComponents.LORE, new ItemLore(List.of(
                    line("player=" + online.getGameProfile().name()),
                    line("团队：" + onlineTeam.name),
                    line(canManage || TeamCommands.hasGuideOrMarketAccess(player)
                            ? "点击邀请加入当前团队"
                            : "需要 910 指南或有效市场权限")
            )));
            container.setItem(playerSlot++, head);
        }
        if (playersTruncated) {
            container.setItem(27, notice(
                    "还有在线玩家未显示",
                    "当前页面最多显示 27 名其他玩家。"
            ));
        }

        int teamSlot = 28;
        List<MarketState> listedTeams = TownMarketMod.teamStore().teams.values().stream()
                .sorted(Comparator.comparing((MarketState value) -> value.name))
                .toList();
        boolean teamsTruncated = listedTeams.size() > 17;
        int teamLimit = teamsTruncated ? 16 : 17;
        for (int index = 0; index < listedTeams.size() && index < teamLimit; index++) {
            MarketState listed = listedTeams.get(index);
            if (teamSlot > 44) {
                break;
            }
            boolean current = listed.id.equals(team.id);
            ItemStack icon = new ItemStack(current ? Items.EMERALD_BLOCK : Items.SHIELD);
            icon.set(DataComponents.CUSTOM_NAME, Component.literal(
                            (current ? "▶ " : "") + listed.name
                    ).withStyle(current ? ChatFormatting.GOLD : ChatFormatting.AQUA));
            icon.set(DataComponents.LORE, new ItemLore(List.of(
                    line("team_id=" + listed.id),
                    line("成员：" + listed.memberRoles.size() + "/" + TeamStore.MAX_TEAM_MEMBERS),
                    line("余额：" + TownMarketMod.formatMoney(listed.balance)),
                    line(current ? "当前所在团队" : "点击查看或加入")
            )));
            container.setItem(teamSlot++, icon);
        }
        if (teamsTruncated) {
            container.setItem(44, notice(
                    "还有其他团队未显示",
                    "当前页面最多显示 17 个团队；管理员命令可查看完整列表。"
            ));
        }
        if (!TownMarketMod.procurementEnabled()) {
            addTeamGrantButton(container, team);
        }
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new TeamManageMenu(id, inventory, container),
                Component.literal("910菜市场 · 团队管理")
        ));
    }

    private static void addTeamGrantButton(SimpleContainer container, MarketState team) {
        ItemStack grantAll = new ItemStack(Items.EMERALD);
        grantAll.set(DataComponents.CUSTOM_NAME, Component.literal("团队权限发放")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        grantAll.set(DataComponents.LORE, new ItemLore(List.of(
                line("给当前团队所有在线且无权限成员发放终端与授权"),
                line("最多 6 人；退出团队后权限与贡献会重置"),
                line("team_id=" + team.id)
        )));
        container.setItem(52, grantAll);
    }

    private static ItemStack notice(String name, String description) {
        ItemStack stack = new ItemStack(Items.BARRIER);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name)
                .withStyle(ChatFormatting.YELLOW));
        stack.set(DataComponents.LORE, new ItemLore(List.of(line(description))));
        return stack;
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput input, Player player) {
        if (slotId == 53 && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.closeContainer();
            return;
        }
        if (slotId == 52 && player instanceof ServerPlayer serverPlayer) {
            MarketState team = TownMarketMod.marketState(serverPlayer);
            if (!TeamCommands.hasGuideOrMarketAccess(serverPlayer)
                    || team.id.equals(TeamStore.DEFAULT_TEAM_ID)) {
                serverPlayer.sendSystemMessage(Component.literal(
                        "需要 910 指南或有效市场权限，并且必须已经加入团队。"
                ).withStyle(ChatFormatting.RED));
                return;
            }
            if (TownMarketMod.procurementEnabled()) {
                return;
            }
            int granted = 0;
            for (ServerPlayer online : serverPlayer.level().getServer()
                    .getPlayerList().getPlayers()) {
                String id = online.getUUID().toString();
                if (!team.isMember(id)
                        || TownMarketMod.teamStore().isAuthorized(online.getUUID())) {
                    continue;
                }
                boolean hadTerminal = TownMarketMod.hasMarketTerminal(online);
                TownMarketMod.grantMarketBook(online);
                if (!hadTerminal) {
                    TownMarketMod.grantTutorial(online);
                }
                granted++;
            }
            TownMarketMod.saveTeamData();
            serverPlayer.sendSystemMessage(Component.literal(
                    granted == 0
                            ? "当前团队成员都已经拥有市场权限。"
                            : "已为 " + granted + " 名团队成员发放终端与授权。"
            ).withStyle(granted == 0 ? ChatFormatting.YELLOW : ChatFormatting.GREEN));
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        clicked(id, 0, ContainerInput.PICKUP, player);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return !player.isRemoved();
    }

    private static Component line(String value) {
        return Component.literal(value).withStyle(ChatFormatting.GRAY);
    }
}
