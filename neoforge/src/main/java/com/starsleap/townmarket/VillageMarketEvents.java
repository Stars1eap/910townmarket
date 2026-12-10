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
        if (event.getEntity() instanceof ServerPlayer player && TownDefense.isTownNpc(target)
                && !(target instanceof MarketGuard guard && guard.isRegistrar())
                && (target instanceof MarketGuard || target instanceof TownResident
                    || TownDefense.withinTown(player.level(), target.blockPosition()))
                && !TownVisits.requireRegistration(player)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS_SERVER);
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player
                && target instanceof net.minecraft.world.entity.npc.villager.Villager villager
                && event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && !player.isShiftKeyDown()) {
            TownStalls.prepare(player.level(), villager);
        }
        if (target.entityTags().contains(ResidentDialogueMenu.RESIDENT_TAG)
                || event.getEntity().isShiftKeyDown() && TownCharacters.isWorkingVillager(target)) {
            if (event.getLevel().isClientSide()) {
                return;
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS_SERVER);
            if (event.getEntity() instanceof ServerPlayer player
                    && !(player.containerMenu instanceof ResidentDialogueMenu)) {
                String name = target.getCustomName() == null
                        ? "910 菜市场居民"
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
                                target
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
                MarketGuard guard = target instanceof MarketGuard sentry ? sentry : null;
                if (guard != null && guard.isRegistrar()) {
                    TownMarketMod.runNextTick(player, () -> TownVisits.openRegistration(player, guard));
                    return;
                }
                if (guard != null && guard.isAlive() && player.distanceToSqr(guard) <= 36) {
                    TownVisits.meet(player, "guard");
                }
                if (guard != null) {
                    TownMarketMod.runNextTick(player, () -> GuardDialogueMenu.open(player, guard));
                }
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
        TownMarketMod.runNextTick(
                player,
                () -> VendorService.open(player, target)
        );
    }
}
