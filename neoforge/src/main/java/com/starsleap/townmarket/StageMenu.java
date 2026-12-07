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

import java.util.ArrayList;
import java.util.List;

public final class StageMenu extends TownMarketMenu {
    private static final int[] CHANNEL_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
    };

    private final ServerPlayer player;
    private final SimpleContainer container;

    private StageMenu(int id, Inventory inventory, SimpleContainer container, ServerPlayer player) {
        super(id, inventory, container);
        this.player = player;
        this.container = container;
        rebuild();
    }

    public static void open(ServerPlayer player) {
        if (TownMarketMod.procurementEnabled()) {
            ProcurementMenu.open(player, false);
            return;
        }
        SimpleContainer container = new SimpleContainer(54);
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new StageMenu(id, inventory, container, player),
                Component.literal("910菜市场 · 阶段任务")
        ));
    }

    private void rebuild() {
        for (int slot = 0; slot < 54; slot++) {
            container.setItem(slot, ItemStack.EMPTY);
        }

        MarketState team = TownMarketMod.marketState(player);
        UnlockRules rules = TownMarketMod.unlockRules();
        StageIconConfig icons = StageIconConfig.load(TownMarketMod.configDirectory());
        List<String> channels = TownMarketMod.stageOrder().stream()
                .filter(channel -> rules.channels.containsKey(channel))
                .toList();
        for (int index = 0; index < channels.size() && index < CHANNEL_SLOTS.length; index++) {
            String channel = channels.get(index);
            boolean unlocked = team.unlockedChannels.contains(channel);
            UnlockRules.Stage stage = rules.channels.get(channel);
            List<Component> lore = new ArrayList<>();
            String description = icons.description(channel);
            if (!description.isBlank()) {
                lore.add(text(description, ChatFormatting.GRAY));
            }
            lore.add(text(unlocked ? "当前：已解锁" : "当前：未解锁",
                    unlocked ? ChatFormatting.GREEN : ChatFormatting.RED));
            if (stage == null) {
                lore.add(text("配置中没有这个渠道", ChatFormatting.GRAY));
            } else if (!stage.modPresent()) {
                lore.add(text("缺少所需模组，本服暂不显示", ChatFormatting.YELLOW));
            } else if (stage.rules.isEmpty()) {
                lore.add(text("没有额外条件", ChatFormatting.GRAY));
            } else {
                for (UnlockRules.Rule rule : stage.rules) {
                    lore.add(text("• " + rule.progressText(team),
                            rule.satisfied(team) ? ChatFormatting.GREEN : ChatFormatting.GRAY));
                }
            }
            container.setItem(CHANNEL_SLOTS[index], icon(
                    icons.icon(channel),
                    (unlocked ? "" : "[锁] ") + TownMarketMod.displayChannelName(channel),
                    lore
            ));
        }

        container.setItem(4, icon(
                Items.CLOCK,
                "团队阶段概览",
                List.of(
                        text("团队：" + team.name + " (" + team.id + ")", ChatFormatting.GRAY),
                        text("已解锁 " + team.unlockedChannels.size()
                                + "/" + TownMarketMod.allChannels().size() + " 个渠道",
                                ChatFormatting.GREEN),
                        text("每一行的绿灯/灰灯代表条件进度", ChatFormatting.DARK_GRAY)
                )
        ));
        container.setItem(49, icon(
                Items.ARROW,
                "返回分类",
                List.of(text("回到 910菜市场首页", ChatFormatting.GRAY))
        ));
        container.setItem(53, icon(
                Items.BARRIER,
                "关闭",
                List.of(text("退出团队阶段页面", ChatFormatting.GRAY))
        ));
        container.setChanged();
        broadcastChanges();
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput input, Player clickedPlayer) {
        if (!(clickedPlayer instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (slotId == 49) {
            serverPlayer.closeContainer();
            TownMarketMod.runNextTick(
                    serverPlayer,
                    () -> TownMarketMod.openReturningMarket(serverPlayer)
            );
        } else if (slotId == 53) {
            serverPlayer.closeContainer();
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

    private static ItemStack icon(net.minecraft.world.item.Item item, String name, List<Component> lore) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name)
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        stack.set(DataComponents.LORE, new ItemLore(lore));
        return stack;
    }

    private static Component text(String value, ChatFormatting color) {
        return Component.literal(value).withStyle(color);
    }

}

