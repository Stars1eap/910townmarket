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
                line("成员：" + team.memberRoles.size()),
                line("你的身份：" + TownMarketMod.roleDisplayName(
                        team.roleOf(player.getUUID().toString())
                )),
                line("可管理=" + team.canManage(player.getUUID().toString())),
                line("team_id=" + team.id)
        )));
        container.setItem(0, card);

        int playerSlot = 1;
        boolean canManage = team.canManage(player.getUUID().toString());
        for (ServerPlayer online : player.level().getServer().getPlayerList().getPlayers()) {
            if (online == player || playerSlot > 27) {
                continue;
            }
            MarketState onlineTeam = TownMarketMod.marketFor(online);
            ItemStack head = new ItemStack(Items.PLAYER_HEAD);
            head.set(DataComponents.CUSTOM_NAME, Component.literal(online.getGameProfile().name())
                    .withStyle(ChatFormatting.WHITE));
            head.set(DataComponents.LORE, new ItemLore(List.of(
                    line("player=" + online.getGameProfile().name()),
                    line("团队：" + onlineTeam.name),
                    line(canManage ? "点击邀请加入当前团队" : "仅创始人或管理员可邀请")
            )));
            container.setItem(playerSlot++, head);
        }

        int teamSlot = 28;
        for (MarketState listed : TownMarketMod.teamStore().teams.values().stream()
                .sorted(Comparator.comparing((MarketState value) -> value.name))
                .toList()) {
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
                    line("成员：" + listed.memberRoles.size()),
                    line("余额：" + TownMarketMod.formatMoney(listed.balance)),
                    line(current ? "当前所在团队" : "点击查看或加入")
            )));
            container.setItem(teamSlot++, icon);
        }
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new TeamManageMenu(id, inventory, container),
                Component.literal("910菜市场 · 团队管理")
        ));
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput input, Player player) {
        if (slotId == 53 && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.closeContainer();
        }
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
