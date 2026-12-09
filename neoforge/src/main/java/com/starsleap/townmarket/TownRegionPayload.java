package com.starsleap.townmarket;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record TownRegionPayload(TownRegion region) implements CustomPacketPayload {
    public static final Type<TownRegionPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(
            TownMarketMod.MOD_ID, "town_region"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TownRegionPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(TownRegion::fromId, TownRegion::id), TownRegionPayload::region, TownRegionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
