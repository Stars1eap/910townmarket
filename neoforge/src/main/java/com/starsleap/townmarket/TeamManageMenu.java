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
                line("共享余额：" + String.format(Locale.ROOT, "%.2f", team.balance)),
                line("团队编号：" + team.id),
                line("成员：" + team.memberRoles.size()),
                line("你的身份：" + TownMarketMod.roleDisplayName(
                        team.roleOf(player.getUUID().toString())
                ))
        )));
        container.setItem(0, card);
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
