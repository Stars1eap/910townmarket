package com.starsleap.townmarket;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class VillageMarketEvents {
    private VillageMarketEvents() {
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        Entity target = event.getTarget();
        if (!target.entityTags().contains(VillageMarketStall.VENDOR_TAG)) {
            return;
        }
        if (event.getLevel().isClientSide()) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS_SERVER);
        if (!(event.getEntity() instanceof ServerPlayer player)
                || player.containerMenu instanceof VendorMenu) {
            return;
        }
        TownMarketMod.runNextTick(
                player,
                () -> VendorService.open(player, target.blockPosition())
        );
    }
}
