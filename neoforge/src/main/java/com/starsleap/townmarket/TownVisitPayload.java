package com.starsleap.townmarket;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record TownVisitPayload(boolean knownVendor, int notice) implements CustomPacketPayload {
    static final int SYNC_ONLY = 0;
    static final int ENTER_REGISTERED = 1;
    public static final int ENTER_UNREGISTERED = 2;
    public static final int ENTER_GATE_REGISTRATION = 3;
    public static final Type<TownVisitPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(
            TownMarketMod.MOD_ID, "town_visit"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TownVisitPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, TownVisitPayload::knownVendor,
            ByteBufCodecs.VAR_INT, TownVisitPayload::notice, TownVisitPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
