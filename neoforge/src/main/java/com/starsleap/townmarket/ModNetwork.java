package com.starsleap.townmarket;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class ModNetwork {
    private ModNetwork() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(ModNetwork::onRegisterPayloads);
    }

    private static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TownRegionPayload.TYPE, TownRegionPayload.CODEC);
        event.registrar("3").playToClient(TownVisitPayload.TYPE, TownVisitPayload.CODEC).playToServer(
                AdminAmountPayload.TYPE,
                AdminAmountPayload.CODEC,
                ModNetwork::handleAdminAmount
        ).playToServer(GateTeamPayload.TYPE, GateTeamPayload.CODEC, (payload, context) ->
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof TeamSetupMenu menu) {
                        menu.submit(player, payload);
                    }
                }));
    }

    private static void handleAdminAmount(
            AdminAmountPayload payload,
            IPayloadContext context
    ) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player
                    && player.containerMenu instanceof MarketGuideMenu menu) {
                menu.applyAdminAmount(
                        player,
                        payload.menuId(),
                        payload.operation(),
                        payload.amount()
                );
            }
        });
    }
}
