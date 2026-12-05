package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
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
import java.util.Locale;

public final class VendorMenu extends TownMarketMenu {
    private VendorMenu(int id, Inventory inventory, SimpleContainer container) {
        super(id, inventory, container);
    }

    public static void open(ServerPlayer player) {
        SimpleContainer container = new SimpleContainer(54);
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            container.setItem(slot, stack.isEmpty()
                    ? ItemStack.EMPTY
                    : appraisalStack(player, stack));
        }
        for (int index = 0; index < VendorShop.size(); index++) {
            container.setItem(36 + index, shopStack(player, index));
        }

        double progress = TownMarketMod.vendorProgress(player);
        boolean rewarded = TownMarketMod.vendorRewarded(player);
        container.setItem(45, named(
                Items.EMERALD,
                "黑市贡献：" + money(progress) + " / 100",
                rewarded
                        ? "你已经领取过黑市终端"
                        : "累计达到 100 后赠送并授权 910菜市场终端",
                "只接收基础物资、家具和装饰",
                "估价使用当前团队市场的实时卖出价"
        ));
        container.setItem(46, named(
                Items.BOOK,
                "掮客说明",
                "点击背包物品查看估价",
                "调整数量后再次确认才会交付",
                "交付的物品会从背包扣除"
        ));
        container.setItem(53, named(Items.BARRIER, "关闭", "退出黑市估价"));

        player.openMenu(new SimpleMenuProvider(
                (id, playerInventory, ignored) ->
                        new VendorMenu(id, playerInventory, container),
                Component.literal("910菜市场 · 黑市估价")
        ));
    }

    private static ItemStack appraisalStack(ServerPlayer player, ItemStack source) {
        ItemStack stack = source.copy();
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        List<Component> lore = new ArrayList<>();
        if (id != null && TownMarketMod.isVendorDonatable(id.toString())) {
            double unit = PreparedFoodRecipes.sellValue(
                    player,
                    TownMarketMod.marketState(player),
                    id.toString(),
                    stack.getMaxStackSize(),
                    1
            );
            lore.add(line("910 黑市价：" + money(unit), ChatFormatting.GREEN));
            lore.add(line("当前估值按市场卖出价实时计算", ChatFormatting.GRAY));
        } else {
            lore.add(line("黑市不接收这种物品", ChatFormatting.RED));
            lore.add(line("只接收允许交易的基础物资和装饰", ChatFormatting.GRAY));
        }
        stack.set(DataComponents.LORE, new ItemLore(lore));
        return stack;
    }

    private static ItemStack shopStack(ServerPlayer player, int index) {
        ItemStack stack = VendorShop.stack(index);
        String itemId = VendorShop.id(index);
        if (stack.isEmpty() || itemId.isBlank() || !TownMarketMod.canBuyItem(player, itemId)) {
            return ItemStack.EMPTY;
        }
        double unit = TownMarketMod.buyCost(
                player,
                itemId,
                stack.getMaxStackSize(),
                1
        );
        List<Component> lore = new ArrayList<>();
        lore.add(line("910 黑市售价：" + money(unit), ChatFormatting.GOLD));
        lore.add(line(
                "今日可买：" + TownMarketMod.remainingDailyBuyLimit(player, itemId),
                ChatFormatting.YELLOW
        ));
        lore.add(line("使用团队共享余额支付", ChatFormatting.GRAY));
        lore.add(line("点击查看数量并再次确认", ChatFormatting.AQUA));
        stack.set(DataComponents.LORE, new ItemLore(lore));
        return stack;
    }

    private static Component line(String text, ChatFormatting color) {
        return Component.literal(text).withStyle(color);
    }

    private static ItemStack named(
            net.minecraft.world.item.Item item,
            String name,
            String... lore
    ) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name)
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        List<Component> lines = new ArrayList<>();
        for (String line : lore) {
            lines.add(line(line, ChatFormatting.GRAY));
        }
        stack.set(DataComponents.LORE, new ItemLore(lines));
        return stack;
    }

    private static String money(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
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
}
