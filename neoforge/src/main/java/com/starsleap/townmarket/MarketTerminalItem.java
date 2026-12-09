package com.starsleap.townmarket;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;

public final class MarketTerminalItem extends Item {
    public MarketTerminalItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            var stack = player.getItemInHand(hand);
            boolean friend = SpecialFriend.enabledIn(serverPlayer.level().getServer());
            boolean warehouseOnly = stack.is(ModItems.AE_WAREHOUSE_LINK.get());
            if (warehouseOnly && !friend) return InteractionResult.PASS;
            boolean bound = friend && TownMarketMod.aeAvailable() && AeIntegration.selectDevice(serverPlayer, stack);
            if (warehouseOnly || bound && player.isShiftKeyDown()) {
                if (TownMarketMod.aeAvailable()) AeIntegration.openWarehouse(serverPlayer, stack);
                else serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal("本实例未安装 AE2；专属供货可走柜台。"));
            } else if (player.isShiftKeyDown()) TownMarketMod.sendGuide(serverPlayer);
            else TownMarketMod.openTerminal(serverPlayer);
            return InteractionResult.SUCCESS_SERVER;
        }
        return InteractionResult.SUCCESS;
    }
}
