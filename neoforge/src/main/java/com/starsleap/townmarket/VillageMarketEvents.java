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
        if (target.entityTags().contains(ResidentDialogueMenu.RESIDENT_TAG)) {
            if (event.getLevel().isClientSide()) {
                return;
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS_SERVER);
            if (event.getEntity() instanceof ServerPlayer player
                    && !(player.containerMenu instanceof ResidentDialogueMenu)) {
                String name = target.getCustomName() == null
                        ? "910城镇居民"
                        : target.getCustomName().getString();
                boolean special = target.entityTags().contains(TownResident.SPECIAL_TAG);
                String role = target instanceof TownResident resident
                        ? resident.npcType()
                        : "resident";
                TownMarketMod.runNextTick(
                        player,
                        () -> ResidentDialogueMenu.open(
                                player,
                                name,
                                special,
                                role,
                                target.getStringUUID()
                        )
                );
            }
            return;
        }
        if (target.entityTags().contains(MarketGuard.GUARD_TAG)) {
            if (event.getLevel().isClientSide()) {
                return;
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS_SERVER);
            if (event.getEntity() instanceof ServerPlayer player
                    && !(player.containerMenu instanceof GuardDialogueMenu)) {
                TownMarketMod.runNextTick(
                        player,
                        () -> GuardDialogueMenu.open(player)
                );
            }
            return;
        }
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
        if (player.level() instanceof net.minecraft.server.level.ServerLevel level) {
            VillageMarketStall.rememberPlacement(
                    level,
                    target.blockPosition().below().offset(0, 0, -2)
            );
        }
        TownMarketMod.runNextTick(
                player,
                () -> VendorService.open(player, target.blockPosition())
        );
    }
}
