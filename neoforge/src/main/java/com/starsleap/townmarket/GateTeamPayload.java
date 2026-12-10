package com.starsleap.townmarket;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record GateTeamPayload(int menuId, String name) implements CustomPacketPayload {
    static final Type<GateTeamPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "gate_team"));
    static final StreamCodec<RegistryFriendlyByteBuf, GateTeamPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GateTeamPayload::menuId,
            ByteBufCodecs.stringUtf8(32), GateTeamPayload::name, GateTeamPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
